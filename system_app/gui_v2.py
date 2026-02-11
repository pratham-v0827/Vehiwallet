import sys
from PyQt5.QtWidgets import (
    QApplication, QWidget, QTableWidget, QTableWidgetItem, QVBoxLayout,
    QPushButton, QHBoxLayout, QMessageBox, QLineEdit, QLabel, QDialog, QFormLayout
)
from PyQt5.QtCore import Qt
import firebase_admin
from firebase_admin import credentials, firestore
from datetime import datetime, timezone

# Initialize Firebase
cred = credentials.Certificate("fueltrackerapp-39888-firebase-adminsdk-fbsvc-0efe21557e.json")
firebase_admin.initialize_app(cred)
db = firestore.client()

# Firestore interaction
COLLECTION = "fuel_logs"

def fetch_fuel_logs():
    docs = db.collection(COLLECTION).order_by("date", direction=firestore.Query.DESCENDING).stream()
    return [{"id": doc.id, **doc.to_dict()} for doc in docs]

def delete_fuel_log(doc_id):
    db.collection(COLLECTION).document(doc_id).delete()

def update_fuel_log(doc_id, data):
    db.collection(COLLECTION).document(doc_id).set(data)

def add_fuel_log(data):
    db.collection(COLLECTION).add(data)

# Dialog for Add/Edit
class FuelLogDialog(QDialog):
    def __init__(self, data=None):
        super().__init__()
        self.setWindowTitle("Fuel Log Entry")
        self.layout = QFormLayout(self)

        self.fields = {}
        labels = ["user_id", "odometer_reading", "fuel_volume", "fuel_price", "fuel_total_cost", "fuel_type", "location", "notes"]
        for label in labels:
            self.fields[label] = QLineEdit(str(data.get(label, "")) if data else "")
            self.layout.addRow(QLabel(label.replace("_", " ").title()), self.fields[label])

        self.save_btn = QPushButton("Save")
        self.save_btn.clicked.connect(self.accept)
        self.layout.addRow(self.save_btn)

    def get_data(self):
        return {
            **{k: float(self.fields[k].text()) if k in ["odometer_reading", "fuel_volume", "fuel_price", "fuel_total_cost"] else self.fields[k].text()
               for k in self.fields},
            "date": datetime.now(timezone.utc)
        }

# Main Window
class FuelLogViewer(QWidget):
    def __init__(self):
        super().__init__()
        self.setWindowTitle("Vehiwallet App")
        self.setGeometry(100, 100, 1100, 500)

        self.layout = QVBoxLayout()
        self.table = QTableWidget()
        self.layout.addWidget(self.table)

        # Control Buttons
        self.button_layout = QHBoxLayout()
        self.add_btn = QPushButton("Add Entry")
        self.edit_btn = QPushButton("Edit Selected")
        self.delete_btn = QPushButton("Delete Selected")

        self.add_btn.clicked.connect(self.add_entry)
        self.edit_btn.clicked.connect(self.edit_entry)
        self.delete_btn.clicked.connect(self.delete_entry)

        for btn in [self.add_btn, self.edit_btn, self.delete_btn]:
            self.button_layout.addWidget(btn)

        self.layout.addLayout(self.button_layout)
        self.setLayout(self.layout)

        self.load_data()

    def load_data(self):
        self.table.clear()
        self.logs = fetch_fuel_logs()
        self.table.setRowCount(len(self.logs))
        self.table.setColumnCount(9)
        self.table.setHorizontalHeaderLabels([
            "ID", "Date", "Odometer", "Volume (L)", "â‚¹/L", "Total â‚¹", "Type", "Location", "Notes"
        ])
        self.table.setColumnHidden(0, True)  # Hide ID

        for row, log in enumerate(self.logs):
            self.table.setItem(row, 0, QTableWidgetItem(log["id"]))
            self.table.setItem(row, 1, QTableWidgetItem(log["date"].strftime("%Y-%m-%d %H:%M")))
            self.table.setItem(row, 2, QTableWidgetItem(str(log.get("odometer_reading", ""))))
            self.table.setItem(row, 3, QTableWidgetItem(str(log.get("fuel_volume", ""))))
            self.table.setItem(row, 4, QTableWidgetItem(str(log.get("fuel_price", ""))))
            self.table.setItem(row, 5, QTableWidgetItem(str(log.get("fuel_total_cost", ""))))
            self.table.setItem(row, 6, QTableWidgetItem(log.get("fuel_type", "")))
            self.table.setItem(row, 7, QTableWidgetItem(log.get("location", "")))
            self.table.setItem(row, 8, QTableWidgetItem(log.get("notes", "")))

    def get_selected_log(self):
        selected = self.table.currentRow()
        if selected < 0:
            return None
        return self.logs[selected]

    def add_entry(self):
        dialog = FuelLogDialog()
        if dialog.exec_():
            data = dialog.get_data()
            add_fuel_log(data)
            self.load_data()

    def edit_entry(self):
        log = self.get_selected_log()
        if not log:
            QMessageBox.warning(self, "Warning", "No row selected.")
            return
        dialog = FuelLogDialog(log)
        if dialog.exec_():
            updated_data = dialog.get_data()
            update_fuel_log(log["id"], updated_data)
            self.load_data()

    def delete_entry(self):
        log = self.get_selected_log()
        if not log:
            QMessageBox.warning(self, "Warning", "No row selected.")
            return
        confirm = QMessageBox.question(self, "Confirm", "Delete this entry?", QMessageBox.Yes | QMessageBox.No)
        if confirm == QMessageBox.Yes:
            delete_fuel_log(log["id"])
            self.load_data()

# Run app
if __name__ == "__main__":
    app = QApplication(sys.argv)
    window = FuelLogViewer()
    window.show()
    sys.exit(app.exec_())

