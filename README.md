# Mon badge

[Français](#français) · [English](#english)

## Français

[**Télécharger Mon-badge.apk pour Android 16 et versions ultérieures**](https://github.com/A-Alva/mon-badge/releases/latest/download/Mon-badge.apk)

Mon badge enregistre tes badges localement et peut vibrer et afficher une animation quand Android signale la proximité d’un lecteur NFC. Cette version ne transmet aucun identifiant au lecteur et ne permet pas d’ouvrir une porte.

### Installation sur ton téléphone

1. Télécharge l’APK ci-dessus sur ton téléphone.
2. Ouvre le fichier et choisis **Installer**. Si Android le demande, autorise l’installation depuis ton navigateur pour cette opération.
3. Active le NFC. Dans **Mon badge**, sélectionne **Ajouter** pour enregistrer ton propre badge ou **Activer la détection** pour écouter les lecteurs à proximité.

Dans **Réglages**, autorise les alarmes précises pour activer les horaires du lundi au vendredi de 9 h à 18 h 30. Tu peux modifier les jours et les heures.

Pour l’animation en veille, ouvre **Écran verrouillé** et autorise l’affichage par-dessus les autres applications. Choisis ensuite **Tester dans 8 secondes** et verrouille l’écran. Ce test simule la détection. La transmission du signal d’un véritable lecteur dépend du téléphone, de son état de veille et du lecteur.

Les données sont chiffrées sur l’appareil, sans sauvegarde automatique. Une désinstallation efface les badges. Pour mettre à jour l’app, installe la nouvelle version directement par-dessus l’ancienne.

### Compilation facultative sur macOS ou Linux

Utilise un JDK 17 ou 21, le SDK Android 36, les Build Tools 36.1.0 et la commande `zip`. Définis `JAVA_HOME` et `ANDROID_HOME`. Pour une compilation personnelle, crée une clé une seule fois dans un dossier privé hors du dépôt.

```bash
mkdir -p -m 700 "$HOME/.mon-badge"
export BADGE_KEYSTORE="$HOME/.mon-badge/signature.p12"
keytool -genkeypair -keystore "$BADGE_KEYSTORE" -storetype PKCS12 -alias mon-badge -keyalg RSA -keysize 3072 -validity 10950
bash build-local.sh
```

Le script demande le mot de passe de signature et produit `build/Mon-badge.apk`. Conserve la même clé pour tes mises à jour. Une compilation signée avec ta clé personnelle ne peut pas mettre à jour l’APK distribué ici.

## English

[**Download Mon-badge.apk for Android 16 or later**](https://github.com/A-Alva/mon-badge/releases/latest/download/Mon-badge.apk)

Mon badge stores your badges on your phone. It can vibrate and show an animation when Android detects a nearby NFC reader. This version does not transmit badge IDs to readers or unlock doors.

### Install on your phone

1. Download the APK above on your phone.
2. Open the file and tap **Install**. If Android prompts you, allow your browser to install apps for this installation.
3. Turn on NFC. The app interface is in French. Tap **Ajouter** (Add) to save your badge or **Activer la détection** (Enable detection) to detect nearby NFC readers.

In **Réglages** (Settings), open **Horaires** (Schedule) and allow exact alarms. The default schedule runs Monday through Friday from 9:00 AM to 6:30 PM. You can change the days and times.

For the lock screen animation, open **Écran verrouillé** (Lock screen) and allow the app to appear over other apps. Tap **Tester dans 8 secondes** (Test in 8 seconds), then lock your phone. This test simulates detection. Whether Android reports a real NFC reader depends on your phone, its sleep state and the reader.

Badges are encrypted on your device. There are no automatic backups. Uninstalling the app deletes your badges. To keep them when updating, install the new APK over the existing version.

### Optional build on macOS or Linux

Use JDK 17 or 21, Android SDK Platform 36, Build Tools 36.1.0 and the `zip` command. Set `JAVA_HOME` and `ANDROID_HOME`. For personal builds, create a signing key once in a private directory outside the repository.

```bash
mkdir -p -m 700 "$HOME/.mon-badge"
export BADGE_KEYSTORE="$HOME/.mon-badge/signature.p12"
keytool -genkeypair -keystore "$BADGE_KEYSTORE" -storetype PKCS12 -alias mon-badge -keyalg RSA -keysize 3072 -validity 10950
bash build-local.sh
```

The script prompts for the signing password and writes `build/Mon-badge.apk`. Keep the same key for future updates. A build signed with your own key cannot update the APK published here.
