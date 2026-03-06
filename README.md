# dynamic-booking-native

This project is a variant of the dynamic booking prototype that generates Java classes at runtime without third-party bytecode libraries. It uses the Java Compiler API to generate, compile, and load classes on the fly.

Quick start:

```bash
cd dynamic-booking-native
mvn -DskipTests package
nohup java -jar target/dynamic-booking-native-0.0.1-SNAPSHOT.jar --spring.config.location=src/main/resources/application.yml > app.log 2>&1 &
```

Open http://localhost:8080/ to use the static UI (copy static files from the other project if desired).# dynamic-booking-native
