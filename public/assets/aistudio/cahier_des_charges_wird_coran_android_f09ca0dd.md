# Cahier des Charges — Application Android « وِردي » (Wird Quotidien du Coran — 100 % Hors-Ligne)

## 1. Présentation générale du projet

### 1.1 Contexte et objectif
Concevoir et développer une application mobile Android native, intégralement en langue arabe (interface et contenu), permettant à l'utilisateur de lire chaque jour un **Wird** (portion quotidienne) du Saint Coran et d'en écouter la **Tilawa** (récitation audio), dans un fonctionnement **100 % hors-ligne** (*offline-first* strict, sans aucune connexion internet requise).

L'application repose sur un moteur de planification équitable : l'utilisateur fixe librement la durée souhaitée pour accomplir une Khatma (par exemple **14 jours**, 7 jours, 30 jours ou toute durée personnalisée), et l'application découpe automatiquement l'intégralité du Coran en portions journalières équilibrées.

### 1.2 Public cible
- Lecteurs arabophones souhaitant instaurer une routine quotidienne de lecture du Coran.
- Utilisateurs en déplacement, en voyage ou dans des zones à connectivité limitée recherchant une solution fiable sans internet.
- Personnes privilégiant le recueillement (aucune publicité, aucune distraction, aucune collecte de données).

### 1.3 Principes directeurs
- **100 % Offline :** aucune permission réseau (`android.permission.INTERNET` volontairement absente du Manifest).
- **100 % Arabe et RTL natif :** toute l'interface, la navigation, les dates et les messages sont rédigés en arabe clair, avec une mise en page de droite à gauche (*Right-to-Left*).
- **Exactitude absolue du texte coranique :** texte certifié conforme au Mushaf de Médine (lecture *Hafs 'an Asim*), vérifié par empreinte cryptographique.
- **Sobriété et confort de lecture :** ergonomie minimaliste, rapide au lancement et respectueuse de la batterie.

---

## 2. Périmètre fonctionnel

### 2.1 Configuration du rythme et planification de la Khatma (إعداد الختمة)
Au premier lancement (et modifiable à tout moment), l'utilisateur configure son plan de lecture :
- **Choix libre du nombre de jours ($$N$$) :**
  - Raccourcis prédéfinis : 7 jours, 14 jours, 21 jours, 30 jours, 60 jours.
  - Saisie personnalisée libre : de **3 à 365 jours**.
- **Date de début :** aujourd'hui ou une date ultérieure (calendrier grégorien et hégirien local).
- **Point de départ :** début du Coran (Sourate Al-Fatiha) ou reprise à partir d'une page / sourate précise.
- **Aperçu immédiat :** affichage clair de la charge quotidienne moyenne avant validation (ex. pour 14 jours : *« 43 صفحة يومياً تقريباً — حوالي 45 دقيقة »*).
- **Gestion dynamique du rythme :**
  - Possibilité de modifier la durée en cours de Khatma avec recalcul automatique sur les pages restantes.
  - Gestion des retards : si un jour est manqué, l'application propose deux options au choix : *rattraper le Wird manqué* (قضاء الورد) ou *répartir le reste sur les jours restants* (إعادة التوزيع).
  - Réinitialisation et démarrage d'une nouvelle Khatma à la clôture (avec historique des Khatmas achevées).

### 2.2 Algorithme de répartition équitable du Coran
Le Coran selon le Mushaf de Médine compte **604 pages** (6 236 versets, 114 sourates, 30 *Ajzaa*, 60 *Ahzab*, 240 *Arbaa*).

#### Mode principal : découpage équitable par pages (par défaut)
Pour un nombre de jours $$N$$ choisi par l'utilisateur, soit $$T = 604$$ pages :
- Quotient de base : $$q = \lfloor 604 / N \rfloor$$
- Reste : $$r = 604 \bmod N$$
- Les $$r$$ premiers jours (ou répartis uniformément via un algorithme de type Bresenham pour éviter tout déséquilibre visuel) reçoivent $$q + 1$$ pages, et les $$N - r$$ autres jours reçoivent $$q$$ pages.

**Exemple concret pour $$N = 14$$ jours :**
- $$604 = 14 \times 43 + 2$$
- 12 jours comportent **43 pages** et 2 jours comportent **44 pages** (ex. Jour 1 : pages 1–44, Jour 2 : pages 45–87, …, Jour 8 : pages 303–346, …, Jour 14 : pages 562–604).
- L'écart maximal entre deux journées quelconques ne dépasse jamais **1 page**.

#### Mode alternatif optionnel : découpage par fin de verset / quart de Hizb
L'utilisateur peut activer dans les paramètres une option **« عدم قطع الآية »** (ne jamais couper un verset à cheval entre deux pages) ou **« تقسيم حسب عدد الكلمات / الآيات »** (répartition équilibrée selon le volume réel de texte, car les premières et dernières pages ont des densités différentes). Dans ce cas, le moteur calcule le poids cumulé en nombre de caractères/mots par verset et place les bornes quotidiennes exactement en fin de verset.

### 2.3 Lecture du Mushaf et suivi du Wird (قراءة الورد والمصحف)
- **Écran d'accueil (Tableau de bord — « ورد اليوم ») :**
  - Carte principale affichant le Wird du jour : plage de sourates/versets, numéros de pages (ex. « من الصفحة 1 إلى 44 »), progression du jour en %, bouton principal **« ابدأ القراءة »** / **« متابعة القراءة »**.
  - Indicateur de progression globale de la Khatma (barre visuelle, pourcentage, jours restants).
  - Bouton explicite de validation manuelle ou automatique à la dernière page du Wird (**« أتممت ورد اليوم »**).
- **Lecteur Mushaf :**
  - Rendu haute fidélité du texte coranique (Rasm Uthmani avec signes de pause/waqf, marques de *Juz'*, *Hizb*, *Rub'* et *Sajda*).
  - Navigation naturelle de droite à gauche (glissement horizontal page par page) + option défilement vertical continu.
  - Bandeau discret indiquant : nom de la sourate, numéro de page, *Juz'*, et avancement dans le Wird du jour (ex. « صفحة 12 من 43 في ورد اليوم »).
  - Marqueur visuel discret signalant la fin exacte du Wird quotidien afin que le lecteur sache où s'arrêter (avec possibilité de continuer librement sur le Wird suivant).
  - **Confort visuel :** 3 thèmes intégrés — Jour / Papier Mushaf (نهاري ورقي), Sépia doux (ليلي دافئ), Sombre OLED (داكن).
  - Maintien de l'écran allumé pendant la lecture (`FLAG_KEEP_SCREEN_ON`), réglable.
  - Réglage de la taille de police (en mode texte Uthmani) et gestion de l'orientation portrait/paysage.
  - Signets / marque-pages (علامات مرجعية) multiples et note personnelle facultative sur un verset.
- **Clôture de Khatma :** affichage du **Douaa de clôture du Coran** (دعاء ختم القرآن) lorsque le dernier Wird est validé, accompagné d'un écran de félicitations sobres et de la proposition de lancer une nouvelle Khatma.

### 2.4 Module de Tilawa — Récitation audio 100 % hors-ligne (التلاوة الصوتية)
Le module de Tilawa permet d'écouter la récitation du Wird du jour ou de n'importe quel passage sans aucune connexion internet.

#### Stratégie audio hors-ligne
Un enregistrement complet du Coran dure environ 22 à 28 heures selon le récitateur. Pour garantir une expérience intégralement hors-ligne tout en maîtrisant l'espace disque :
- **Récitateur complet embarqué (par défaut) :** encodage en **Opus 24–32 kbps (mono, 24 kHz)**, offrant une voix parfaitement claire et fluide pour un volume total maîtrisé d'environ **260 à 350 Mo** pour les 114 sourates.
- **Livraison hors-ligne :**
  - Sur Google Play : utilisation de **Play Asset Delivery (mode `install-time`)**, téléchargé automatiquement avec l'application sans jamais nécessiter de serveur applicatif ni d'accès réseau à l'exécution.
  - Hors Play Store (APK autonome) : bundle complet incluant le pack audio local, ou importation d'un pack audio officiel depuis la mémoire interne / carte SD (dossier local) pour ajouter d'autres récitateurs sans internet.

#### Fonctionnalités du lecteur de Tilawa
- **Synchronisation verset par verset :** surlignage visuel dynamique du verset récité à l'écran et changement de page automatique (grâce à une base SQLite embarquée des horodatages `start_ms` / `end_ms` par verset).
- **Mode « Écouter le Wird du jour » (استماع لورد اليوم) :** lecture enchaînée qui démarre au début du Wird (ou à la dernière position) et s'arrête automatiquement à la fin du Wird quotidien.
- **Contrôles de lecture complets :** lecture/pause, verset précédent/suivant, avance/retour rapide, barre de progression.
- **Vitesse de lecture :** 0,75x, 1,0x, 1,25x, 1,5x (sans altération de la tonalité vocale).
- **Mode répétition (التكرار) :** répéter un verset (1x, 3x, 5x, infini) ou une plage de versets (utile pour la méditation et la révision).
- **Lecture en arrière-plan :** service dédié (*Foreground Service*) permettant d'écouter écran éteint, avec notification média en arabe, contrôles sur l'écran de verrouillage et compatibilité écouteurs filaires / Bluetooth.
- **Gestion des interruptions :** pause automatique lors d'un appel téléphonique ou d'une autre source audio (*Audio Focus*).
- **Minuterie de veille (مؤقت النوم) :** arrêt automatique après 15, 30, 45 minutes ou à la fin du Wird / de la sourate en cours.

### 2.5 Rappels locaux, index, recherche et statistiques
- **Rappels quotidiens hors-ligne (التنبيهات) :**
  - Notification locale quotidienne à l'heure choisie par l'utilisateur (ex. 05:30 ou 21:00).
  - Rappel secondaire facultatif si le Wird du jour n'est pas encore validé en fin de journée.
  - Persistance après redémarrage du téléphone (`RECEIVE_BOOT_COMPLETED`).
- **Indexation rapide (الفهرس) :**
  - Liste des 114 sourates (nom en arabe, lieu de révélation مكي/مدني, nombre de versets, page).
  - Navigation par *Juz'* (30), *Hizb* (60) et numéro de page direct.
- **Recherche locale instantanée (البحث) :**
  - Recherche plein texte 100 % locale (SQLite FTS5) sur les 6 236 versets.
  - Normalisation arabe transparente : tolérance à l'absence de voyelles (*tashkeel*), unification des formes d'Alif (`أ إ آ ا`), du Ta Marbuta (`ة ه`) et de l'Alif Maqsura (`ى ي`).
- **Statistiques et historique (الإحصائيات) :**
  - Calendrier mensuel des jours accomplis, série de jours consécutifs (سلسلة الأيام المتتالية), nombre total de pages lues, temps estimé de lecture/écoute, nombre de Khatmas complétées.

---

## 3. Spécifications UX / UI (Interface en arabe)

### 3.1 Architecture des écrans
| Écran | Nom arabe | Rôle principal |
| :--- | :--- | :--- |
| Accueil / Tableau de bord | الورد اليومي | Voir le Wird du jour, progression, lancer lecture ou Tilawa |
| Lecteur Mushaf + Tilawa | المصحف | Lire le texte coranique, barre audio rétractable en bas |
| Planification / Khatma | خطة الختمة | Choisir le nombre de jours (ex. 14), calendrier des Wirds, recalibrage |
| Index & Recherche | الفهرس والبحث | Parcourir sourates/Ajzaa, signets, recherche par mots-clés |
| Statistiques | الإنجاز | Suivi de régularité, calendrier, historique des Khatmas |
| Paramètres | الإعدادات | Thème, police, options de découpage, rappels, gestion audio locale |

### 3.2 Identité visuelle et typographie
- **Direction :** RTL intégral (`android:supportsRtl="true"`, `LayoutDirection.Rtl` forcé).
- **Typographie :**
  - Texte coranique : police vectorielle **KFGQPC Uthmanic Script HAFS** (ou glyphes page-par-page du Complexe du Roi Fahd) embarquée dans `res/font` / `assets`.
  - Interface utilisateur : police arabe moderne très lisible (ex. **IBM Plex Sans Arabic**, **Cairo** ou **Tajawal**).
- **Palette chromatique :** teintes sobres et apaisantes (vert émeraude profond, doré discret, fond papier ivoire `#FAF6EE` en mode jour, noir pur `#000000` / anthracite `#121212` en mode nuit OLED).
- **Accessibilité :** contraste minimum WCAG AA (4,5:1), zones tactiles $$\ge 48\text{ dp}$$, compatibilité **TalkBack** en arabe pour les contrôles d'interface.

---

## 4. Architecture technique Android

### 4.1 Stack technologique recommandée
- **Langage :** Kotlin (100 %).
- **UI :** Jetpack Compose avec Material 3 (support natif du RTL et des thèmes dynamiques).
- **Architecture :** Clean Architecture + MVVM (couches `data`, `domain`, `ui`), flux réactifs via Kotlin Coroutines & `StateFlow`.
- **Injection de dépendances :** Hilt.
- **Base de données locale :** Room (SQLite) + base pré-remplie embarquée dans `assets/databases/quran.db` avec index `FTS5`.
- **Préférences utilisateur :** Jetpack DataStore (Preferences).
- **Lecture audio (Tilawa) :** AndroidX **Media3 (ExoPlayer)** + `MediaSessionService` pour la gestion arrière-plan, notification système et commandes média.
- **Planification des rappels :** `AlarmManager` (avec gestion propre des permissions d'alarme exacte sur Android 12+) et `WorkManager` pour la synchronisation interne quotidienne.

### 4.2 Schéma de données local (entités principales)
1. **`surahs`** : `id (1..114)`, `name_ar`, `revelation_type`, `ayah_count`, `start_page`.
2. **`ayahs`** : `id (1..6236)`, `surah_id`, `ayah_number`, `text_uthmani`, `text_normalized` (pour recherche FTS5), `page_number (1..604)`, `juz_number (1..30)`, `hizb_quarter (1..240)`, `char_weight`.
3. **`audio_timings`** : `reciter_id`, `surah_id`, `ayah_number`, `file_ref`, `start_ms`, `end_ms`.
4. **`khatma_plans`** : `id`, `title`, `total_days`, `split_mode` (`PAGES` | `WEIGHT_AYAH`), `start_date`, `start_page`, `status` (`ACTIVE` | `COMPLETED` | `ARCHIVED`), `created_at`.
5. **`daily_wirds`** : `id`, `plan_id`, `day_index (1..N)`, `scheduled_date`, `start_page`, `end_page`, `start_ayah_id`, `end_ayah_id`, `is_completed`, `completed_at`.
6. **`bookmarks`** : `id`, `ayah_id`, `page_number`, `label`, `note`, `created_at`.
7. **`reading_logs`** : `id`, `date`, `pages_read`, `audio_seconds_listened`.

### 4.3 Permissions Android (principe de moindre privilège)
- **Permissions autorisées :**
  - `POST_NOTIFICATIONS` (Android 13+) : pour les rappels quotidiens du Wird.
  - `FOREGROUND_SERVICE` et `FOREGROUND_SERVICE_MEDIA_PLAYBACK` : pour la Tilawa en arrière-plan.
  - `RECEIVE_BOOT_COMPLETED` : pour reprogrammer les rappels après redémarrage.
  - `WAKE_LOCK` : maintien de la lecture audio fluide écran éteint.
- **Permissions strictement interdites :** `INTERNET`, `ACCESS_NETWORK_STATE`, `READ_CONTACTS`, localisation, identifiants publicitaires.

---

## 5. Exigences non fonctionnelles

| Critère | Exigence cible |
| :--- | :--- |
| **Compatibilité OS** | Android 7.0 (API 24) à Android 16+ (API 36), smartphones et tablettes |
| **Performance** | Démarrage à froid < 1,5 s ; changement de page à 60/120 fps sans saccade ; recherche FTS5 < 100 ms |
| **Intégrité coranique** | Vérification SHA-256 de la base coranique au build ; aucune modification dynamique du texte |
| **Stockage** | Application cœur (texte + UI) < 25 Mo ; pack audio complet Opus ≈ 260–350 Mo |
| **Confidentialité** | Zéro télémétrie, zéro SDK tiers de tracking, 100 % des données restent sur l'appareil |
| **Sauvegarde locale** | Export/Import manuel optionnel de la progression et des signets en fichier JSON local |
| **Fiabilité hors-ligne** | Testée et certifiée fonctionnelle à 100 % en mode avion permanent |

---

## 6. Plan de tests et validation

1. **Tests unitaires (Domain) :**
   - Vérification de l'algorithme de division équitable sur un large éventail de durées ($$N \in \{3, 7, 14, 15, 29, 30, 40, 100, 365\}$$) : somme exacte = 604 pages, absence de trous ou de doublons, écart maximal $$\le 1$$ page.
   - Vérification du recalcul en cas de retard, d'avance ou de changement de durée en cours de Khatma.
   - Tests de normalisation arabe pour la recherche textuelle.
2. **Validation textuelle et typographique :**
   - Audit visuel des ligatures, diacritiques (*tashkeel*), signes de *waqf* et alignement RTL sur différentes densités d'écran (`hdpi` à `xxxhdpi`).
3. **Tests audio (Tilawa) :**
   - Synchronisation audio/surlignage sur les transitions de sourates et de pages.
   - Arrêt automatique précis à la fin du Wird du jour.
   - Comportement lors d'appels entrants, déconnexion casque Bluetooth, mise en veille prolongée et mode économie d'énergie.
4. **Tests terrain hors-ligne :**
   - Installation et parcours complet d'une Khatma en mode avion activé dès le premier lancement.

---

## 7. Découpage prévisionnel et livrables

### Phases de réalisation suggérées
- **Phase 1 — Cadrage, données et maquettes (2 semaines) :** préparation et vérification de la base SQLite (texte Uthmani + index FTS5 + timestamps audio), encodage audio Opus, maquettes Figma en arabe RTL.
- **Phase 2 — Cœur applicatif & Planificateur (3 semaines) :** architecture Kotlin/Compose, moteur de découpage équitable sur $$N$$ jours, gestion de la Khatma, tableau de bord et suivi de progression.
- **Phase 3 — Lecteur Mushaf & Navigation (3 semaines) :** affichage fidèle des 604 pages, thèmes Jour/Sépia/Nuit, signets, index sourates/Ajzaa, recherche locale.
- **Phase 4 — Module Tilawa hors-ligne (3 semaines) :** intégration Media3/ExoPlayer, synchronisation verset par verset, lecture limitée au Wird, répétition, arrière-plan et packaging Play Asset Delivery.
- **Phase 5 — Rappels, statistiques, QA et livraison (2 semaines) :** notifications locales, statistiques, tests complets en mode avion, optimisation taille/batterie et génération de l'AAB/APK signé.

### Livrables attendus
- Code source complet (dépôt Git propre, documenté) et scripts de préparation de la base coranique.
- Maquettes UI/UX complètes (RTL arabe).
- Binaire Android signé (`.aab` pour Play Store + `.apk` autonome).
- Rapport de tests (unitaires, intégrité du texte, performances et audio hors-ligne).
