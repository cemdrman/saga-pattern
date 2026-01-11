FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY common/pom.xml ./common/
COPY order-service/pom.xml ./order-service/
COPY payment-service/pom.xml ./payment-service/
COPY inventory-service/pom.xml ./inventory-service/
COPY shipping-service/pom.xml ./shipping-service/
RUN mvn dependency:go-offline -B
COPY common ./common
COPY order-service ./order-service
RUN mvn clean package -DskipTests -pl order-service -am

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=build /app/order-service/target/order-service-*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]

