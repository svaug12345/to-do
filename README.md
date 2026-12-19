# To Do

Appli Android toute simple pour noter ses tâches du jour, avec des listes spécifiques à côté (valise, courses…).

**Installer :** [ToDo.apk](https://github.com/svaug12345/to-do/releases/latest/download/ToDo.apk) (dernière version)

## Utilisation
- **Ajouter** : la barre du bas. Coller une liste crée une tâche par ligne.
- **Cocher** : le rond. **Supprimer** : la croix, ou glisser la ligne sur le côté. « Annuler » reste 10 secondes.
- **Modifier** ou changer de liste : toucher le texte.
- **Listes spécifiques** : « + Liste ». Menu ⋮ pour renommer, supprimer, tout décocher ou remettre à zéro.
- **Pro** : masquée. Menu ⋮ → « Ouvrir la liste Pro » ; elle se referme après 10 minutes hors de l'appli.
- **Widget** : les tâches du jour. Menu ⋮ → « Poser le widget ».
- **Recevoir une liste** d'une autre appli : Partager → To Do.

## Mises à jour
À l'ouverture, l'appli compare sa version à la dernière publiée ici (`Updates.kt`). S'il y a mieux, un bandeau propose de l'installer. Recherche manuelle : menu ⋮ → Réglages.

**Publier une version** : augmenter `versionCode` et `versionName` dans `app/build.gradle.kts`, puis envoyer sur `main`. Le robot (`.github/workflows/build.yml`) teste, compile, signe et publie.

## Google Sheet (pour que Claude lise et complète les listes)
Le classeur « To Do » est dans Google Drive. À faire une fois :
1. Ouvrir le classeur, puis Extensions → Apps Script.
2. Remplacer le contenu par celui de [`google/Code.gs`](google/Code.gs) et enregistrer.
3. Déployer → Nouveau déploiement → Application Web. Exécuter en tant que : **Moi**. Accès : **Tout le monde**. Autoriser.
4. Copier l'adresse qui finit par `/exec` et la coller dans l'appli (menu ⋮ → Réglages), ou la partager vers To Do.

⚠️ Cette adresse donne accès aux tâches : ne jamais la mettre dans ce dépôt, qui est public.

**Ajouter une tâche par le classeur** (à la main ou par Claude) : onglet « Tâches », une ligne avec Liste et Tâche, Identifiant vide. Liste vide = « Du jour » ; un nom inconnu crée la liste. Le téléphone la reçoit à l'ouverture de l'appli, sinon environ toutes les 30 minutes.

**Après une modification de `Code.gs`** : Déployer → Gérer les déploiements → ✏️ → Nouvelle version (l'adresse ne change pas).

## Le code (`app/src/main/java/com/svaug/todo/`)
| Fichier | Rôle |
|---|---|
| `Tasks.kt` | Les règles : modifications, découpage d'une liste, annulation, versions (testé par `TasksTest.kt`). Mêmes règles dans `Code.gs` |
| `Model.kt` | L'état de l'appli et sa sauvegarde |
| `Screen.kt` | L'interface (Jetpack Compose) |
| `Widget.kt` | Le widget (Glance) |
| `Sync.kt` | L'échange avec le Google Sheet, qui fait référence ; hors réseau, les modifications attendent |
| `Updates.kt` | La recherche de mise à jour |
| `Theme.kt` | Couleurs de la charte SV et icônes |

## Versions
- **1.0.1** (19 déc. 2026) : recherche de mise à jour plus fiable en 4G.
- **1.0.0** (19 déc. 2026) : première version.
