# Phase 2 — Configuration matérielle (ESP32 + Capteurs)

**Statut :** ✅ Terminée (côté ESP32)  
**Référence :** [esp32/DOSSIER_DEVELOPPEMENT.md](./esp32/DOSSIER_DEVELOPPEMENT.md)

---

## ✅ Ce qui a été fait

- [x] Carte retenue : **ESP32 NodeMCU-32S**
- [x] Capteur accéléromètre : **MPU6050** (I2C)
- [x] Capteur température : **DHT22** (GPIO)
- [x] Identification matérielle des capteurs via straps GPIO
- [x] Firmware principal : `esp32-BLE-MPU5-DHT.cpp`

---

## 🔌 Câblage validé

### MPU6050 (I2C)
| MPU6050 | ESP32       |
|---------|-------------|
| VCC     | 3.3V        |
| GND     | GND         |
| SDA     | GPIO 21     |
| SCL     | GPIO 22     |

### DHT22
| DHT22   | ESP32       |
|---------|-------------|
| VCC     | 3.3V        |
| GND     | GND         |
| DATA    | GPIO 4 |

### Identification hardware (ID 1 à 10)
Straps résistifs vers GND lus en `INPUT_PULLUP` :

| GPIO  | Bit |
|-------|-----|
| GPIO25 | BIT0 |
| GPIO26 | BIT1 |
| GPIO32 | BIT2 |
| GPIO33 | BIT3 |

| ID  | Straps actifs (vers GND)     |
|-----|------------------------------|
| ID1 | aucun                        |
| ID2 | GPIO25                       |
| ID3 | GPIO26                       |
| ID4 | GPIO26 + GPIO25              |
| ID5 | GPIO32                       |
| ID6 | GPIO32 + GPIO25              |
| ID7 | GPIO32 + GPIO26              |
| ID8 | GPIO32 + GPIO26 + GPIO25     |
| ID9 | GPIO33                       |
| ID10| GPIO33 + GPIO25              |

> ✅ IDs 1, 2, 3 validés — connexion simultanée ID1 + ID3 validée

---

## 📦 Bibliothèques PlatformIO utilisées

- `Adafruit MPU6050`
- `Adafruit Unified Sensor`
- `DHT sensor library` (Adafruit)
- `ESP32 BLE Arduino`

---

## ⏱️ Paramètres confirmés dans le firmware principal

- Lecture MPU6050 visée à **1 kHz** (`SAMPLE_INTERVAL_US = 1000`)
- Lecture DHT22 toutes les **5 secondes** (`DHT_READ_INTERVAL_MS = 5000`)
- DHT22 initialisée avec une temporisation de **2 s** avant la première lecture valide

---

## 🖼️ Schémas

Voir le dossier [`esp32/images/`](./esp32/images/)

---

## ➡️ Prochaine étape

→ [Phase 3 : Communication BLE](./phase3.md)
