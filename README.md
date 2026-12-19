# To Do

Appli Android toute simple pour noter ses tâches du jour, avec deux listes : **Perso** et **Pro**.

**Installer :** [ToDo.apk](https://github.com/svaug12345/to-do/releases/latest/download/ToDo.apk) (dernière version)

## Utilisation
- **Ajouter** : la barre du bas. Coller une liste crée une tâche par ligne.
- **Cocher** : le rond. La tâche passe en bas ; « Tout effacer » vide les terminées.
- **Supprimer** : la croix, ou glisser la ligne sur le côté. « Annuler » la remet à sa place.
- **Modifier** ou changer de liste : toucher le texte.
- **Recevoir une liste** (de Claude, d'un mail…) : Partager → To Do, puis choisir Perso ou Pro.

Les tâches restent sur le téléphone : rien n'est envoyé sur Internet ni dans ce dépôt, qui est public.

## Mises à jour
À l'ouverture, l'appli compare sa version à la dernière publiée ici (`Updates.kt`). S'il y a mieux, un bandeau propose de l'installer. Recherche manuelle : bouton ⓘ.

**Publier une version** : augmenter `versionCode` et `versionName` dans `app/build.gradle.kts`, puis envoyer sur `main`. Le robot (`.github/workflows/build.yml`) teste, compile, signe et publie.

## Le code (`app/src/main/java/com/svaug/todo/`)
| Fichier | Rôle |
|---|---|
| `Tasks.kt` | Les règles : enregistrement, découpage d'une liste, annulation, comparaison des versions (testé par `TasksTest.kt`) |
| `Model.kt` | L'état de l'appli et sa sauvegarde |
| `Screen.kt` | L'interface (Jetpack Compose) |
| `Updates.kt` | La recherche de mise à jour |
| `Theme.kt` | Couleurs de la charte SV et icônes |

## Versions
- **1.0.0** (19 déc. 2026) : première version.
