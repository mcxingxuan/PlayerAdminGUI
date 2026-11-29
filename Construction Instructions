构建环境：JDK 21，Maven 3.9+。

方式一（Maven）：
    mvn clean package
    产物：target/PlayerAdminGUI-1.2.0.jar

方式二（仅 javac，需本地有 spigot-api 1.21.1）：
    javac -encoding UTF-8 --release 21 -cp spigot-api-1.21.1-R0.1-SNAPSHOT.jar -d .build $(find src/main/java -name '*.java')
    cp -r src/main/resources/* .build/
    jar cf PlayerAdminGUI-1.2.0.jar -C .build .

客户端资源说明：
- 交付的 PlayerAdminGUI-1.2.0.jar 已内置 Windows / Android 客户端。
- 为减小源码包体积，源码目录未重复放入 80 MB 的 exe 和 apk。
- 如需从源码重新打出完整 jar，把 PlayerAdminGUI-Client-1.2.0.exe 和
  PlayerAdminGUI-Android-1.2.0.apk 放到 src/main/resources/clients/，再执行上面的打包命令。
