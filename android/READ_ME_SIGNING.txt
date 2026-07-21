===========================================================
NIGHT SHIFT ROUTINE - APP SIGNING & PUBLISHING INFO
===========================================================

This document contains critical information for publishing your app to the Google Play Store.
KEEP THIS INFORMATION PRIVATE AND BACK UP THE KEYSTORE FILE.

-----------------------------------------------------------
1. KEYSTORE DETAILS (Your "Digital Signature")
-----------------------------------------------------------
Keystore File: release-key.jks
Location: C:/Users/kmont/Downloads/Routine/android/release-key.jks
Alias: routine-alias
Password: routine-password

IMPORTANT: If you lose 'release-key.jks', you will NEVER be able to update your app on the Play Store again. Back it up to a secure cloud drive or a USB stick.

-----------------------------------------------------------
2. SIGNED APP BUNDLE (.AAB)
-----------------------------------------------------------
This is the file you actually upload to the Google Play Console.
Location: C:/Users/kmont/Downloads/Routine/android/app/build/outputs/bundle/release/app-release.aab

-----------------------------------------------------------
3. HOW TO BUILD A NEW VERSION
-----------------------------------------------------------
Whenever you make code changes and want to create a new version for the Play Store:

1. Open a terminal in the 'android' folder.
2. Run the following command:
   ./gradlew :app:bundleRelease

The new signed bundle will appear in the same 'outputs' folder mentioned in section 2.

-----------------------------------------------------------
4. CONFIGURATION FILES
-----------------------------------------------------------
- keystore.properties: This file tells the build system where your key is and what the passwords are. It is currently set up to use the passwords above.
- .gitignore: I have configured this to hide your .jks and .properties files from Git for security.

-----------------------------------------------------------
5. RECOMMENDED VIEWING FORMAT
-----------------------------------------------------------
You can read this file (.txt) in any text editor (Notepad, TextEdit, etc.).
I have also provided a more detailed 'walkthrough.artifact.md' in the .artifacts folder, which is best viewed inside Android Studio (it has a nice 'Preview' mode for Markdown files).

===========================================================
SAFE CODING!
===========================================================
