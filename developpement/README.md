# 📁 Dossier de Développement — Android ESP32 NodeMCU MPU DHT

Ce dossier regroupe toutes les notes, phases et décisions prises au cours du développement du projet.

---

## 🎯 Objectif du Projet

Développer une application Android qui communique avec un **ESP32 NodeMCU-32S** via **BLE** pour :
- Lire les données du capteur **MPU6050** (accéléromètre — mesure d'impacts type chute de judo)
- Lire les données du capteur **DHT22** (température)
- Recevoir les trames en temps réel (`id,mg,temp` et `id=...;mg=...;temp=...`)
- Gérer jusqu'à **10 capteurs simultanés** identifiés par GPIO hardware (straps vers GND)
- Porter la **logique de calibration et de détection d'impact** côté Android (pas côté ESP32)

---

## 📋 Phases du Projet

| Phase | Titre | Statut | Fichier |
|-------|-------|--------|---------|
| 1 | Initialisation du projet Android | ✅ Fait | [phase1.md](./phase1.md) |
| 2 | Configuration matérielle (ESP32 + capteurs) | ✅ Fait côté ESP32 | [phase2.md](./phase2.md) |
| 3 | Communication BLE | ✅ Fait côté ESP32 / 🟡 Base Android mono-capteur faite | [phase3.md](./phase3.md) |
| 4 | Réception et affichage des données | 🟡 Visualisation mono-capteur faite | [phase4.md](./phase4.md) |
| 5 | Interface utilisateur (UI/UX) | 🔲 À faire | [phase5.md](./phase5.md) |
| 6 | Tests et débogage | ✅ Blocage levé | [phase6.md](./phase6.md) |
| 7 | Optimisation et finalisation | 🟡 En cours | [phase7.md](./phase7.md) |

---

## ⚠️ État actuel

- Blocage BLE Android levé: trames visibles dans l'app
- Validation OK sur **2 systèmes** (`Judo1` et `Judo3`) en réception rapide
- Parsing Android compatible avec les deux formats ESP32:
  - `id,mg,temp`
  - `id=...;mg=...;temp=...`
- Détails de validation et traces: [phase6.md](./phase6.md)

---

## 🧰 Stack Technique

### Android
- **Langage :** Kotlin
- **UI :** Jetpack Compose
- **Architecture :** MVVM (à implémenter)
- **Communication :** BLE (Bluetooth Low Energy)

### ESP32
- **Carte :** ESP32 NodeMCU-32S
- **Langage :** C++ (PlatformIO)
- **Capteurs :** MPU6050 (I2C), DHT22 (GPIO)
- **Communication :** BLE — profil UART-like (Nordic UART Service)
- **Firmware actuel :** `esp32-BLE-MPU5-DHT.cpp`
- **Formats trame supportés :** `id,mg,temp` (ex: `3,981,24.7`) et `id=...;mg=...;temp=...` (ex: `id=1;mg=38;temp=20.5`)
- **Brochage confirmé :** MPU `SDA=21`, `SCL=22` ; DHT22 `DATA=4` ; IDs `25/26/32/33`
- **Caractéristique réellement exposée :** TX notify `6e400003-b5a3-f393-e0a9-e50e24dcca9e`

---

## 📂 Référence ESP32

Le dossier [`esp32/`](./esp32/) contient le projet ESP32 complet issu du dépôt
[esp32NodeMCU-MPU6050-BLE](https://github.com/patrickdcp77/esp32NodeMCU-MPU6050-BLE) :

```
esp32/
├── DOSSIER_DEVELOPPEMENT.md   ← 📖 Document de référence complet
├── README.md
├── platformio.ini
├── images/                    ← Schémas et photos
└── sources/                   ← Tous les firmwares .cpp
    ├── esp32-BLE-MPU5-DHT.cpp          ← ✅ Firmware principal actuel
    ├── esp32-BLE-MPU4-identiteHardware.cpp
    ├── esp32-BLE-MPU3-EnvoiSommeAccelero.cpp
    ├── esp32-BLE-MPU2-ImpactJudo.cpp
    ├── esp32-BLE-MPU1.cpp
    └── esp32-BLE-envoiSimpleSalut.cpp  ← Validation BLE minimale
```

---

## 📅 Journal des décisions

Voir le fichier [decisions.md](./decisions.md) pour l'historique des choix techniques.

