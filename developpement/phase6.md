# Phase 6 — Tests et Débogage

**Statut :** ✅ Terminé (blocage Android BLE levé)  
**Référence :** [esp32/DOSSIER_DEVELOPPEMENT.md §6 et §8.3](./esp32/DOSSIER_DEVELOPPEMENT.md)

---

## 🎯 Objectifs

- [x] Tester la connexion BLE Android ↔ ESP32 en situation réelle
- [x] Vérifier le parsing des trames `id,mg,temp` et `id=...;mg=...;temp=...`
- [ ] Tester la détection d'impact (seuil + cooldown)
- [ ] Tester sur plusieurs capteurs simultanés
- [ ] Écrire des tests unitaires (parseur, ImpactDetector)
- [ ] Tester les cas d'erreur (perte BLE, trame malformée, déconnexion)

---

## ✅ Blocage levé (Mars 2026)

**Symptôme initial observé sur téléphone :**
- Les systèmes `Judo1`, `Judo3` sont détectés (RSSI OK)
- Le système sélectionné passe en `Connecting`
- Aucune trame n'arrivait dans la vue

**Constat terrain :**
- Le même capteur envoie bien des données dans **nRF Connect**
- Le firmware ESP32 est bien `esp32-BLE-MPU5-DHT.cpp`

**Résultat après correctifs :**
- Réception de trames confirmée dans l'app Android
- Validation sur 2 systèmes (`Judo1`, `Judo3`)
- Compatible avec cadence d'envoi rapide
- Trames visibles avec les deux formats:
  - `id,mg,temp`
  - `id=1;mg=38;temp=20.5`

---

## 🧪 Cas de test Android

| Test | Résultat attendu | Statut |
|------|-----------------|--------|
| Connexion BLE au premier capteur | Connexion établie en < 5s | ✅ |
| Activation notify sur TX | Trames reçues en continu | ✅ |
| Parsing `3,981,24.7` | id=3, mg=981, temp=24.7 | ✅ |
| Parsing `id=1;mg=38;temp=20.5` | id=1, mg=38, temp=20.5 | ✅ |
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
- Réception continue validée sur 2 capteurs en parallèle (`Judo1`, `Judo3`)
- Parsing valide de trames `id,mg,temp` et `id=...;mg=...;temp=...`
- Affichage en direct de `ID`, `mg`, `temp` dans la carte "Visualisation du système"

---

## 📋 Checklist de recette — 10 capteurs

> Procédure issue du `DOSSIER_DEVELOPPEMENT.md §8.3`

Firmware requis : `esp32-BLE-MPU5-DHT.cpp`

Pour chaque capteur :
1. Le nom BLE annonce l'ID attendu (ex: `ESP32-BLE-MPU-SUM-03`)
2. La trame reçue est au format `id,mg,temp` ou `id=...;mg=...;temp=...`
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

### Mises à jour Android appliquées (2026-03-12)

- `BleManager` renforcé pour la réception:
  - activation CCCD en `notify` ou `indicate` selon propriétés de la caractéristique TX
  - fallback `readCharacteristic` démarré seulement si la caractéristique est lisible
  - arrêt du fallback dès qu'une trame `notify` valide est reçue
  - logs `BleManager` ajoutés: connexion, découverte services, écriture CCCD
- Parsing BLE amélioré:
  - nouveau parseur `parseBleFrames(...)` tolérant les payloads concaténés/bruités
  - limitation des messages d'erreur de parsing (throttle) pour éviter le spam UI
- UI de diagnostic ajoutée:
  - compteur `Trames reçues`
  - compteur `Trames ignorées`
  - `Dernière source` (`notify` ou `read`)
  - `Dernière trame brute`
  - panneau `Panneau debug BLE` visible à l'écran avec l'historique récent des événements:
    - scan démarré/arrêté
    - nombre de systèmes détectés
    - connexion GATT demandée
    - état BLE (`Scanning`, `Connecting`, `Connected`, `Disconnected`)
    - MTU / découverte des services / CCCD
    - première trame reçue ou erreur bloquante

### Procédure de test terrain recommandée

1. Couper nRF Connect pour libérer la connexion BLE du capteur.
2. Ouvrir l'app Android, lancer `Scanner`, puis `Connecter` sur le système (ex: `Judo3`).
3. Vérifier que l'état passe `Connecting` -> `Connected`.
4. Observer dans la carte:
   - `Trames reçues` augmente
   - `Dernière source` passe à `notify` (ou `read` en fallback)
   - `Dernière trame brute` ressemble à `id,mg,temp` ou `id=...;mg=...;temp=...`
5. En cas d'échec, capturer les logs BLE:

```bash
adb logcat -v time | grep -Ei "BleManager|BluetoothGatt|android_esp32nodemcu_mpu_dht"
```

### Journal rapide

- 2026-03: Détection BLE et RSSI OK sur téléphone
- 2026-03: Données visibles dans nRF Connect, mais pas dans l'app Android
- 2026-03: Correctifs Android ajoutés côté `BleManager`:
  - robustesse notify/CCCD
  - fallback de lecture périodique TX
  - timeout connexion + retry `discoverServices()`
- 2026-03-12: Ajout diagnostics UI (`trames reçues/ignorées/source`) et parseur multi-trames côté Android
- 2026-03-12: Ajout d'un panneau debug BLE visible dans l'interface pour suivre les étapes de connexion en direct sans passer par logcat
- 2026-03-12: Parseur Android élargi au format key/value `id=...;mg=...;temp=...`
- 2026-03-12: Validation terrain réussie sur 2 systèmes (`Judo1`, `Judo3`) avec émission rapide

---

## ➡️ Prochaine étape

→ [Phase 7 : Optimisation et finalisation](./phase7.md)
