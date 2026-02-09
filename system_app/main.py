import firebase_admin
from firebase_admin import credentials, firestore
from datetime import datetime

# Load your service account key
cred = credentials.Certificate("fueltrackerapp-39888-firebase-adminsdk-fbsvc-0efe21557e.json")
firebase_admin.initialize_app(cred)

# Connect to Firestore
db = firestore.client()

# Add a new fuel log entry
doc_ref = db.collection("fuel_logs").document()

doc_ref.set({
    "user_id": "pratham123",
    "date": datetime.utcnow(),
    "odometer_reading": 45231,
    "fuel_volume": 32.5,
    "fuel_price": 104.5,
    "fuel_total_cost": round(32.5 * 104.5, 2),
    "fuel_type": "Petrol",
    "location": "HP Pump, Bengaluru",
    "notes": "Test entry from Python"
})

print("✅ Fuel log added successfully!")
