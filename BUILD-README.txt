PAREKOY MUSIC BOT - HOW TO BUILD THE APK ON WINDOWS

1. Unzip the Parekoy source anywhere, for example C:\Parekoy. A short path with no special
   characters works best.
2. Open the folder and double-click build.bat.
3. Wait until it says SUCCESS or FAILED, then press any key to close the window.
4. The APK is in the output folder, named Parekoy-<version>.apk, for example Parekoy-1.9.4.apk.

WHAT build.bat DOES
- Step 1 checks the project files and the signing key (signing\debug.keystore).
- Step 2 looks for Java 17 or newer. If there is none, it downloads Java 17 (Temurin, about
  190 MB) into the tools folder.
- Step 3 looks for the Android SDK. If there is none, it downloads the Android command-line
  tools, accepts the licenses, and installs Android 35 and build-tools 35.0.0 and 34.0.0 into
  the tools folder. No NDK is needed, because the native libraries are already in the project.
- Step 4 shows your latest git commit and how many files you changed but did not commit.
  If the project has a git remote and you have no uncommitted changes, it asks if you want
  to get the newest commits first (git pull). No is chosen after 20 seconds. Your own changes
  are never overwritten.
- Step 5 builds the signed APK with Gradle. The first build downloads Gradle and the libraries,
  so it can take 10 minutes or more. Later builds are faster.
- Step 6 checks the APK's key with apksigner. The SHA-256 must be
  436bbb34a14a586da77fae4e66f795570c296ad92432ab302170eec330b915ef
  If it is different, build.bat stops with WRONG KEY. Do not release that APK.
- Step 7 copies the APK to the output folder.

The first run needs the internet and about 2 GB of free space. Later runs skip the setup
and only build. Nothing is installed outside the project folder except Gradle's download
cache in C:\Users\<your name>\.gradle. No admin rights are needed.

THE SIGNING KEY
app\build.gradle signs every build (debug and release) with signing\debug.keystore and reads
the passwords from signing\keystore-passwords.txt. It no longer uses the computer's own
C:\Users\<your name>\.android\debug.keystore. So an APK built on any computer has the same key
as Parekoy 1.0 to 1.9.3 and installs over the app on the phones, keeping their saved servers.
Keep the signing folder private and backed up. If the key is lost, no update can be installed
over the app again.

IF SOMETHING GOES WRONG
- The logs are in the tools folder: build-log.txt (the build), sdk-install.txt (Android SDK),
  apk-certs.txt (the key check).
- To start the setup over, delete the tools folder and run build.bat again.
- If a download fails, check the internet connection and run build.bat again.

On Linux or macOS, run ./build.sh instead. It does the same steps.
