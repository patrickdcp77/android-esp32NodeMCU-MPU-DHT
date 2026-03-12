# Phase 5 — Interface Utilisateur (UI/UX)

**Statut :** 🔲 À faire  
**Date :** —

---

## 🎯 Objectifs

- [ ] Concevoir les écrans principaux (wireframe)
- [ ] Implémenter l'écran d'accueil / connexion
- [ ] Implémenter l'écran de tableau de bord (dashboard)
- [ ] Afficher les jauges / graphiques pour MPU6050
- [ ] Afficher les cartes de température et humidité (DHT)
- [ ] Gérer les états : chargement, erreur, données reçues

---

## 🖥️ Écrans prévus

### 1. Écran de connexion
- Saisie de l'adresse IP ou du broker MQTT
- Bouton "Connecter"
- Indicateur de statut de connexion

### 2. Dashboard principal
- **Carte MPU6050 :**
  - Accélération X / Y / Z
  - Gyroscope X / Y / Z
  - (optionnel) Représentation 3D ou graphique
- **Carte DHT :**
  - 🌡️ Température (°C)
  - 💧 Humidité (%)
- Indicateur de dernière mise à jour

---

## 🎨 Composants Jetpack Compose à créer

```
ui/
├── screens/
│   ├── ConnectionScreen.kt
│   └── DashboardScreen.kt
├── components/
│   ├── SensorCard.kt
│   ├── MpuDisplay.kt
│   └── DhtDisplay.kt
└── viewmodel/
    └── SensorViewModel.kt
```

---

## 📝 Notes

> _(À compléter au fur et à mesure)_

---

## ➡️ Prochaine étape

→ [Phase 6 : Tests et débogage](./phase6.md)

