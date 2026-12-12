const now = new Date();

db.device_profiles.updateOne(
  { deviceId: "valve-1042" },
  {
    $set: {
      deviceId: "valve-1042",
      maxPressureBar: 8.0,
      maxTemperatureCelsius: 60.0,
      minBatteryPercent: 15,
      updatedAt: now
    },
    $setOnInsert: {
      createdAt: now
    }
  },
  { upsert: true }
);

db.device_profiles.createIndex({ deviceId: 1 }, { unique: true });
