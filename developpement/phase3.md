# Phase 3 — Communication BLE (ESP32 ↔ Android)

**Statut :** ✅ Terminée (côté ESP32) / 🟡 Base Android mono-capteur implémentée  
**Référence :** [esp32/DOSSIER_DEVELOPPEMENT.md](./esp32/DOSSIER_DEVELOPPEMENT.md)

---

## ✅ Ce qui a été fait (côté ESP32)

- [x] Service BLE de type UART-like inspiré NUS
- [x] Envoi des données via `notify()` conditionné au CCCD actif
- [x] Trame compacte `id,mg,temp` validée
- [x] Test avec **nRF Connect** validé

---

## 📡 Profil BLE — UUIDs retenus

| Rôle | UUID |
|------|------|
| Service | `6e400001-b5a3-f393-e0a9-e50e24dcca9e` |
| TX — ESP32 → Android (notify) | `6e400003-b5a3-f393-e0a9-e50e24dcca9e` |

> Le firmware `esp32-BLE-MPU5-DHT.cpp` **n'instancie actuellement que la caractéristique TX**.
> L'UUID RX `6e400002-b5a3-f393-e0a9-e50e24dcca9e` reste une convention NUS possible,
> mais n'est **pas exposé dans cette variante**.

---

## 📦 Format de trame BLE

```
id,mg,temp
```
Exemple : `3,981,24.7`

| Champ | Signification |
|-------|---------------|
| `id`  | Identifiant matériel du capteur (1..10) |
| `mg`  | Accélération dynamique en milli-g (`abs(norme - 1g) × 1000`) |
| `temp`| Température DHT22 en °C (mise à jour toutes les 5 s) |

Cadences confirmées par le firmware :
- acquisition MPU : objectif **1 kHz**
- rafraîchissement DHT22 : **5 s**

---

## 🔧 À faire côté Android

- [x] Ajouter la permission BLE dans `AndroidManifest.xml`
  ```xml
  <uses-permission android:name="android.permission.BLUETOOTH_SCAN" />
  <uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
  <uses-feature android:name="android.hardware.bluetooth_le" android:required="true" />
  ```
- [x] Scanner les devices BLE dont le nom contient `ESP32-BLE-MPU`
- [x] Se connecter et activer `Notify` sur la caractéristique TX
- [x] Parser la trame `id,mg,temp`
- [ ] Ne pas dépendre d'une caractéristique RX tant qu'elle n'est pas ajoutée au firmware
- [ ] Gérer la reconnexion automatique en cas de perte de connexion
- [ ] Gérer la connexion simultanée de plusieurs capteurs

---

## ✅ Réalisation Android actuelle

Une première base Android est maintenant en place pour **un seul système BLE à la fois** :

- scan BLE filtré sur le service du firmware ESP32
- liste des systèmes détectés
- sélection/connexion à un système
- abonnement `Notify` sur la TX
- parsing de la trame `id,mg,temp`
- affichage de :
  - l'ID du système
  - l'accélération totale (`mg`) interprétée comme niveau d'engagement physique
  - la température corporelle

L'état interne Android conserve déjà une `Map<Int, SensorFrame>` pour préparer le futur **multi-capteurs**.

---

## 📦 Dépendance Android

BLE natif Android (pas de librairie externe nécessaire) :
```kotlin
// Utilisation de android.bluetooth.BluetoothGatt (API Android standard)
```

---

## ⚠️ Points d'attention (retours d'expérience ESP32)

- Vérifier que le client active bien les notifications (CCCD) avant de recevoir des données
- Si les trames sont tronquées : demander un MTU plus grand (`requestMtu(247)`)
- Nom BLE annoncé par l'ESP32 : `ESP32-BLE-MPU-SUM-<id>` (ex: `ESP32-BLE-MPU-SUM-03`)

---

## ➡️ Prochaine étape

→ [Phase 4 : Réception et affichage des données](./phase4.md)
