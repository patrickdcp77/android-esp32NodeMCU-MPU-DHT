# Phase 4 — Réception et affichage des données

**Statut :** 🟡 Base mono-capteur implémentée  
**Date :** —

---

## 🎯 Objectifs

- [x] Parser la trame `id,mg,temp` reçue via BLE
- [x] Modéliser les données (data classes Kotlin)
- [x] Mettre en place un ViewModel (MVVM)
- [x] Préparer plusieurs capteurs simultanés (map par ID)
- [x] Afficher `mg` (accélération dynamique en milli-g)
- [x] Afficher `temp` (température DHT22)
- [ ] Implémenter la logique de **détection d'impact** côté Android :
  - Phase de repos (calibration baseline)
  - Définition du seuil personnalisé
  - Cooldown anti-double-détection
- [ ] Mise à jour en temps réel via `StateFlow`

---

## ✅ Réalisation actuelle

L'application Android affiche déjà pour le système sélectionné :

- le **nom BLE** du système choisi
- son **ID reçu**
- son **engagement physique** à partir de `mg`
- une jauge simple d'engagement
- sa **température corporelle**
- la **trame brute** reçue pour faciliter le debug

Le design retenu permet de connecter et visualiser d'abord **un seul système**, tout en gardant une structure extensible au multi-systèmes.

---

## 📐 Modèle de données (proposition)

```kotlin
data class SensorFrame(
    val id: Int,           // ID matériel du capteur (1..10)
    val mg: Int,           // Accélération dynamique en milli-g
    val temp: Float,       // Température en °C
    val timestamp: Long = System.currentTimeMillis()
)

data class SensorState(
    val latestFrame: SensorFrame?,
    val isConnected: Boolean = false,
    val impactDetected: Boolean = false
)
```

---

## 📡 Parser la trame BLE

```kotlin
fun parseBleFrame(raw: String): SensorFrame? {
    return try {
        val parts = raw.trim().split(",")
        SensorFrame(
            id   = parts[0].toInt(),
            mg   = parts[1].toInt(),
            temp = parts[2].toFloat()
        )
    } catch (e: Exception) {
        null // trame malformée ignorée
    }
}
```

---

## 🎯 Logique de détection d'impact (côté Android)

```kotlin
class ImpactDetector(
    var threshold: Int = 500,      // seuil en milli-g (à calibrer)
    val cooldownMs: Long = 1000L   // anti-double-détection
) {
    private var lastImpactTime = 0L

    fun check(mg: Int): Boolean {
        val now = System.currentTimeMillis()
        return if (mg >= threshold && (now - lastImpactTime) > cooldownMs) {
            lastImpactTime = now
            true
        } else false
    }
}
```

---

## 📝 Notes

> _(À compléter au fur et à mesure)_

---

## ➡️ Prochaine étape

→ [Phase 5 : Interface utilisateur](./phase5.md)
