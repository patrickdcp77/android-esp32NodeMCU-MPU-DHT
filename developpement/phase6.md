# Phase 6 — Tests et Débogage

**Statut :** 🟡 En cours (blocage Android BLE: pas de données)  
**Référence :** [esp32/DOSSIER_DEVELOPPEMENT.md §6 et §8.3](./esp32/DOSSIER_DEVELOPPEMENT.md)

---

## 🎯 Objectifs

- [ ] Tester la connexion BLE Android ↔ ESP32 en situation réelle
- [ ] Vérifier le parsing de la trame `id,mg,temp`
- [ ] Tester la détection d'impact (seuil + cooldown)
- [ ] Tester sur plusieurs capteurs simultanés
- [ ] Écrire des tests unitaires (parseur, ImpactDetector)
- [ ] Tester les cas d'erreur (perte BLE, trame malformée, déconnexion)

---

## 🚧 Blocage actuel (Mars 2026)

**Symptôme observé sur téléphone :**
- Les systèmes `Judo1`, `Judo3` sont détectés (RSSI OK)
- Le système sélectionné passe en `Connecting`
- Aucune trame `id,mg,temp` n'arrive dans la vue

**Constat terrain :**
- Le même capteur envoie bien des données dans **nRF Connect**
- Le firmware ESP32 est bien `esp32-BLE-MPU5-DHT.cpp`

**Impact :**
- Bloque la validation fonctionnelle de la Phase 4 côté Android

---

## 🧪 Cas de test Android

| Test | Résultat attendu | Statut |
|------|-----------------|--------|
| Connexion BLE au premier capteur | Connexion établie en < 5s | 🟡 (détection OK, connexion instable) |
| Activation notify sur TX | Trames reçues en continu | 🔴 (pas de trames reçues) |
| Parsing `3,981,24.7` | id=3, mg=981, temp=24.7 | 🔲 |
| Parsing trame malformée | null retourné, pas de crash | 🔲 |
| Immobile : `mg` proche de 0 | Affichage stable ~0 | 🔲 |
| Impact fort : `mg` > seuil | Impact détecté, alerte UI | 🔲 |
| Cooldown anti-double-détection | 2e impact ignoré si < 1s | 🔲 |
| Connexion simultanée ID1 + ID3 | 2 cartes affichées en parallèle | 🔲 |
| Perte BLE d'un capteur | Message d'erreur, reconnexion auto | 🔲 |
| Rotation écran | Les données restent affichées | 🔲 |

---

## 🧭 Hypothèses de cause (priorisées)

1. Handshake GATT incomplet sur certains téléphones Android (CCCD/notify)
2. Découverte de service/caractéristique BLE non finalisée dans la séquence connect
3. Callback Android `onCharacteristicChanged` non déclenché sur ce device
4. Conflit de timing MTU / `discoverServices()` / activation notify

---

## 🔬 Plan de diagnostic immédiat

- [ ] Vérifier que l'état passe bien `Connecting -> Connected` sur téléphone
- [ ] Vérifier présence du service `6e400001-...` et de la TX `6e400003-...`
- [ ] Tracer si `onDescriptorWrite` (CCCD) est appelé et son code retour
- [ ] Tracer si `onCharacteristicChanged` est appelé
- [ ] Tracer le fallback `readCharacteristic` (démarré / valeurs lues)
- [ ] Capturer un logcat BLE pendant 60 s de connexion

Commande logcat recommandée:
```bash
adb logcat | grep -Ei "BluetoothGatt|Gatt|BLE|android_esp32nodemcu_mpu_dht"
```

---

## ✅ Critères de sortie du blocage

- L'état Android passe en `Connected` sur au moins 1 capteur
- Réception continue d'au moins **1 trame/s** pendant 2 minutes
- Parsing valide de trames `id,mg,temp` sans erreur
- Affichage en direct de `ID`, `mg`, `temp` dans la carte "Visualisation du système"

---

## 📋 Checklist de recette — 10 capteurs

> Procédure issue du `DOSSIER_DEVELOPPEMENT.md §8.3`

Firmware requis : `esp32-BLE-MPU5-DHT.cpp`

Pour chaque capteur :
1. Le nom BLE annonce l'ID attendu (ex: `ESP32-BLE-MPU-SUM-03`)
2. La trame reçue est au format `id,mg,temp`
3. Le champ `id` correspond bien au câblage GPIO
4. À l'immobile, `mg` reste proche de 0
5. En mouvement, `mg` augmente puis redescend
6. `temp` est présente et évolue lentement (toutes les 5 s)
7. Connexion stable pendant 2 minutes

| ID | Validé |
|----|--------|
| ID1 | ✅ (déjà validé côté ESP32) |
| ID2 | ✅ (déjà validé côté ESP32) |
| ID3 | ✅ (déjà validé côté ESP32) |
| ID4 | 🔲 |
| ID5 | 🔲 |
| ID6 | 🔲 |
| ID7 | 🔲 |
| ID8 | 🔲 |
| ID9 | 🔲 |
| ID10| 🔲 |

---

## 🐛 Bugs connus (côté ESP32 — résolus)

| # | Description | Solution appliquée |
|---|-------------|-------------------|
| 1 | `esp_ble_gatts_send_notify rc=-1` | Conditionner `notify()` au CCCD actif |
| 2 | Trames tronquées dans nRF Connect | Payload compact + `requestMtu(247)` |
| 3 | Bruit terminal dégrade les performances | `DEBUG=0` + `CORE_DEBUG_LEVEL=0` |

---

## 📝 Notes

### Journal rapide

- 2026-03: Détection BLE et RSSI OK sur téléphone
- 2026-03: Données visibles dans nRF Connect, mais pas dans l'app Android
- 2026-03: Correctifs Android ajoutés côté `BleManager`:
  - robustesse notify/CCCD
  - fallback de lecture périodique TX
  - timeout connexion + retry `discoverServices()`

---

## ➡️ Prochaine étape

→ [Phase 7 : Optimisation et finalisation](./phase7.md)
