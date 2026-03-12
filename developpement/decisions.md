# 📋 Journal des Décisions Techniques

Ce fichier retrace les choix techniques importants pris au cours du projet.

---

## Modèle de décision

```
## [DATE] — [Sujet]
**Décision :** ...
**Raison :** ...
**Alternatives écartées :** ...
```

---

## [Mars 2026] — Langage Android

**Décision :** Kotlin + Jetpack Compose  
**Raison :** Standard actuel recommandé par Google pour le développement Android moderne  
**Alternatives écartées :** Java, XML layouts

---

## [Antérieur] — Protocole de communication ESP32 ↔ Android

**Décision :** **BLE (Bluetooth Low Energy)** — service UART-like inspiré du Nordic UART Service  
**Raison :** Adapté aux objets portables, faible consommation, suffisant pour des trames courtes à haute cadence  
**UUIDs retenus :**
- Service : `6e400001-b5a3-f393-e0a9-e50e24dcca9e`
- TX (ESP32 → Android, notify) : `6e400003-b5a3-f393-e0a9-e50e24dcca9e`
- RX cible théorique (Android → ESP32, write) : `6e400002-b5a3-f393-e0a9-e50e24dcca9e`

**Remarque :** le firmware principal `esp32-BLE-MPU5-DHT.cpp` expose aujourd'hui **la TX notify uniquement** ; l'UUID RX n'est pas instancié dans cette variante.  

**Alternatives écartées :** WiFi + MQTT, WebSocket (trop lourds pour ce cas d'usage embarqué)

---

## [Antérieur] — Carte microcontrôleur

**Décision :** **ESP32 NodeMCU-32S**  
**Raison :** BLE intégré, puissance de calcul suffisante, compatible PlatformIO  
**Alternatives écartées :** NodeMCU ESP8266 (pas de BLE natif)

---

## [Antérieur] — Capteur température/humidité

**Décision :** **DHT22**  
**Raison :** Plus précis que le DHT11 (0.1°C vs 1°C), plage de mesure plus large  
**Alternatives écartées :** DHT11 (moins cher mais moins précis)

---

## [Antérieur] — Format de trame BLE

**Décision :** Trame compacte texte `id,mg,temp` (ex: `3,981,24.7`)  
**Raison :** Payload court = moins de risque de troncature MTU, parsing Android simple et robuste  
**Alternatives écartées :** JSON (trop verbeux pour des événements rapides)

---

## [Antérieur] — Calcul de l'accélération transmise

**Décision :** Envoyer l'**accélération dynamique** = `abs(norme - 1g)` en milli-g  
**Raison :** Base proche de 0 à l'immobile → seuil de détection d'impact plus naturel  
**Détails :**
- Échelle accél : `±16g`
- Conversion : `raw / 2048.0`
- Norme : `sqrt(ax² + ay² + az²)`
- Dynamique : `abs(norme - 1.0)` × 1000 → en milli-g

**Alternatives écartées :** Envoyer la norme brute (valeur ~1000 mg au repos, seuil moins lisible)

---

## [Antérieur] — Identification des capteurs (multi-capteurs)

**Décision :** ID matériel encodé via **straps GPIO vers GND** (4 GPIO → 16 combinaisons)  
**Raison :** Évite le reflash unitaire pour chaque capteur  
**GPIO retenus :** BIT0=GPIO25, BIT1=GPIO26, BIT2=GPIO32, BIT3=GPIO33  
**IDs validés :** ID1, ID2, ID3 — connexion simultanée ID1 + ID3 validée  
**Alternatives écartées :** ID logiciel en firmware (nécessite un flash par unité)

---

## [Antérieur] — Condition d'envoi BLE notify

**Décision :** N'envoyer `notify()` **que si le client a activé les notifications** (CCCD actif)  
**Raison :** Évite l'erreur `esp_ble_gatts_send_notify rc=-1`  
**Alternatives écartées :** Notify inconditionnel (cause des erreurs et dégradations)

---

## [Antérieur] — Où porter la logique de détection d'impact

**Décision :** **Côté application Android** (calibration, seuil, cooldown anti-double-détection)  
**Raison :** Plus flexible, pas besoin de reflasher l'ESP32 pour ajuster les paramètres  
**Alternatives écartées :** Logique côté ESP32 (rigide, nécessite reflash pour tout changement)

---

## [Mars 2026] — Firmware principal retenu

**Décision :** `esp32-BLE-MPU5-DHT.cpp` (dans `src/`)  
**Raison :** Intègre ID hardware + accélération dynamique + température DHT22 dans une trame unique  
**Constantes confirmées par le code :** `DHT_PIN=4`, `SAMPLE_INTERVAL_US=1000`, `DHT_READ_INTERVAL_MS=5000`  
**Alternatives :** Voir les variantes dans `developpement/esp32/sources/`

---

## [Mars 2026] — Stratégie temporaire de debug BLE Android

**Décision :** Côté Android, combiner:
- souscription `notify` sur TX
- **fallback** de lecture périodique `readCharacteristic` sur TX
- timeout de connexion + relance `discoverServices()`

**Raison :** Sur téléphone, scan/RSSI OK mais absence de trames dans l'app, alors que nRF Connect reçoit bien les données.

**Alternatives écartées :**
- Debug uniquement côté firmware ESP32 (insuffisant car nRF Connect valide déjà l'émission)
- Suppression du notify pour ne garder que le read (moins efficace en régime nominal)

---

## [Mars 2026] — Stabilisation de la découverte des services GATT côté Android

**Décision :** retarder légèrement `discoverServices()` après la connexion BLE, journaliser les services réellement exposés, demander une lecture initiale de TX après abonnement CCCD, et rafraîchir le cache GATT à la fermeture.

**Raison :** sur téléphone, les ESP32 étaient bien détectés au scan, mais l'application restait sans trame avec un timeout `services non découverts`, alors que **nRF Connect** lisait correctement les données. Le séquencement `connexion → MTU → discoverServices immédiat` était trop fragile selon la pile Bluetooth Android du terminal.

**Effets attendus :**
- meilleure compatibilité avec les téléphones qui retardent la disponibilité GATT juste après `STATE_CONNECTED`
- diagnostic plus clair des UUID effectivement découverts
- première trame visible plus vite grâce à une lecture immédiate si la TX supporte `READ`

**Alternatives écartées :**
- augmenter seulement le timeout global sans changer l'ordre des opérations
- supposer un défaut firmware alors que la validation par nRF Connect montrait que l'ESP32 émettait bien

---

## [Mars 2026] — Compatibilité dual-format des trames BLE côté Android

**Décision :** le parseur Android accepte désormais deux formats entrants:
- `id,mg,temp`
- `id=...;mg=...;temp=...`

**Raison :** le firmware ESP32 et les outils terrain (nRF Connect) exposent des trames key/value (`id=1;mg=38;temp=20.5`) selon les variantes, alors que l'app Android attendait initialement surtout le CSV compact. Cette compatibilité évite une perte de données sans imposer un reflash firmware.

**Validation terrain :**
- réception confirmée sur **2 systèmes** (`Judo1`, `Judo3`)
- fonctionnement confirmé avec envoi rapide des trames

**Alternatives écartées :**
- imposer un seul format côté firmware (plus fragile en phase d'intégration)
- maintenir uniquement `id,mg,temp` côté Android (provoquait des trames ignorées)

