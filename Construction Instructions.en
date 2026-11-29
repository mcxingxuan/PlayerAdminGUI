Build environment: JDK 21, Maven 3.9+.

Option 1 (Maven):
    mvn clean package
    Output: target/PlayerAdminGUI-1.2.0.jar

Option 2 (javac only; requires a local spigot-api 1.21.1):
    javac -encoding UTF-8 --release 21 -cp spigot-api-1.21.1-R0.1-SNAPSHOT.jar -d .build $(find src/main/java -name '*.java')
    cp -r src/main/resources/* .build/
    jar cf PlayerAdminGUI-1.2.0.jar -C .build .

Client resources:
- The delivered PlayerAdminGUI-1.2.0.jar already bundles the Windows / Android clients.
- To keep the source package small, the 80 MB exe and apk are not duplicated in the source tree.
- If you need to rebuild a complete jar from source, place PlayerAdminGUI-Client-1.2.0.exe and
  PlayerAdminGUI-Android-1.2.0.apk into src/main/resources/clients/, then run the packaging command above.
