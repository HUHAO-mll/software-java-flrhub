# flrhub-java

Spring Boot backend project for FLR Hub.

## Requirements

- JDK 21
- Maven 3.9+
- MySQL 8

## Run

```powershell
mvn spring-boot:run
```

Health check:

```text
http://localhost:8080/api/health
```

Default database configuration expects MySQL on `localhost:3307`:

```yaml
database: java_demo
username: java
password: java123
```
