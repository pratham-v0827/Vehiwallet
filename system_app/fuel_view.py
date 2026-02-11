import sys
from PyQt5.QtWidgets import QApplication, QWidget, QTableWidget, QTableWidgetItem, QVBoxLayout
import firebase_admin
from firebase_admin import credentials, firestore
from datetime import datetime

# Initialize Firebase
cred = credentials.Certificate("fueltrackerapp-39888-firebase-adminsdk-fbsvc-0efe21557e.json")
firebase_admin.initialize_app(cred)
db = firestore.client()

# Fetch fuel log data from Firestore
def fetch_fuel_logs():
    docs = db.collection("fuel_logs").order_by("date", direction=firestore.Query.DESCENDING).stream()
    entries = []
    for doc in docs:
        data = doc.to_dict()
        entries.append(data)
    return entries

# Create PyQt GUI
class FuelLogViewer(QWidget):
    def __init__(self):
        super().__init__()
        self.setWindowTitle("Fuel Log Viewer")
        self.setGeometry(100, 100, 900, 400)

        self.layout = QVBoxLayout()
        self.table = QTableWidget()
        self.layout.addWidget(self.table)
        self.setLayout(self.layout)

        self.load_data()

    def load_data(self):
        logs = fetch_fuel_logs()
        self.table.setRowCount(len(logs))
        self.table.setColumnCount(8)
        self.table.setHorizontalHeaderLabels([
            "Date", "Odometer", "Volume (L)", "₹/L", "Total ₹", "Type", "Location", "Notes"
        ])

        for row, log in enumerate(logs):
            self.table.setItem(row, 0, QTableWidgetItem(log["date"].strftime("%Y-%m-%d %H:%M")))
            self.table.setItem(row, 1, QTableWidgetItem(str(log["odometer_reading"])))
            self.table.setItem(row, 2, QTableWidgetItem(str(log["fuel_volume"])))
            self.table.setItem(row, 3, QTableWidgetItem(str(log["fuel_price"])))
            self.table.setItem(row, 4, QTableWidgetItem(str(log["fuel_total_cost"])))
            self.table.setItem(row, 5, QTableWidgetItem(log["fuel_type"]))
            self.table.setItem(row, 6, QTableWidgetItem(log["location"]))
            self.table.setItem(row, 7, QTableWidgetItem(log["notes"]))

# Run the app
if __name__ == "__main__":
    app = QApplication(sys.argv)
    window = FuelLogViewer()
    window.show()
    sys.exit(app.exec_())
