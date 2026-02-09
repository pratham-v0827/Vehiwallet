from kivy.app import App
from kivy.uix.boxlayout import BoxLayout
from kivy.uix.label import Label
from kivy.uix.textinput import TextInput
from kivy.uix.button import Button
from kivy.uix.popup import Popup
from kivy.uix.scrollview import ScrollView
from kivy.uix.gridlayout import GridLayout
from datetime import datetime, timezone
import firebase_admin
from firebase_admin import credentials, firestore

# Firebase initialization
cred = credentials.Certificate("fueltrackerapp-39888-firebase-adminsdk-fbsvc-0efe21557e.json")
firebase_admin.initialize_app(cred)
db = firestore.client()
COLLECTION = "fuel_logs"

class FuelLogForm(BoxLayout):
    def __init__(self, refresh_callback, **kwargs):
        super().__init__(**kwargs)
        self.orientation = 'vertical'
        self.refresh_callback = refresh_callback

        self.inputs = {}
        fields = ["user_id", "odometer_reading", "fuel_volume", "fuel_price", "fuel_total_cost", "fuel_type", "location", "notes"]
        for field in fields:
            self.add_widget(Label(text=field.replace("_", " ").title()))
            ti = TextInput(multiline=False)
            self.inputs[field] = ti
            self.add_widget(ti)

        self.add_btn = Button(text="Add Entry")
        self.add_btn.bind(on_press=self.submit)
        self.add_widget(self.add_btn)

    def submit(self, instance):
        try:
            data = {
                k: float(self.inputs[k].text) if k in ["odometer_reading", "fuel_volume", "fuel_price", "fuel_total_cost"]
                else self.inputs[k].text for k in self.inputs
            }
            data["date"] = datetime.now(timezone.utc)
            db.collection(COLLECTION).add(data)
            popup = Popup(title='Success', content=Label(text='Log added successfully!'), size_hint=(0.6, 0.3))
            popup.open()
            self.refresh_callback()
        except Exception as e:
            popup = Popup(title='Error', content=Label(text=str(e)), size_hint=(0.8, 0.3))
            popup.open()

class FuelLogList(BoxLayout):
    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self.orientation = 'vertical'
        self.refresh_logs()

    def refresh_logs(self):
        self.clear_widgets()
        self.add_widget(Label(text="Fuel Log Entries", size_hint_y=None, height=30))

        scroll = ScrollView(size_hint=(1, 1))
        layout = GridLayout(cols=1, spacing=10, size_hint_y=None)
        layout.bind(minimum_height=layout.setter('height'))

        logs = db.collection(COLLECTION).order_by("date", direction=firestore.Query.DESCENDING).stream()
        for doc in logs:
            log = doc.to_dict()
            text = f"{log['date'].strftime('%Y-%m-%d %H:%M')} | Odo: {log.get('odometer_reading', '')} | ₹{log.get('fuel_total_cost', '')} | {log.get('location', '')}"
            layout.add_widget(Label(text=text, size_hint_y=None, height=30))

        scroll.add_widget(layout)
        self.add_widget(scroll)

class FuelDashboard(BoxLayout):
    def __init__(self, **kwargs):
        super().__init__(**kwargs)
        self.orientation = 'vertical'
        self.padding = 10
        self.spacing = 10

        self.log_list = FuelLogList(size_hint=(1, 0.6))
        self.log_form = FuelLogForm(refresh_callback=self.log_list.refresh_logs, size_hint=(1, 0.4))

        self.add_widget(self.log_list)
        self.add_widget(self.log_form)

class FuelTrackerApp(App):
    def build(self):
        self.title = 'Fuel Tracker Dashboard'
        return FuelDashboard()

if __name__ == '__main__':
    FuelTrackerApp().run()
