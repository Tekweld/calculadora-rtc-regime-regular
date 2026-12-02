# --- Estágio 1: gera o banco SQLite (Flyway) e compila o JAR (Java 25) ---
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY . .
RUN mkdir -p ./calculadora/db \
 && ./mvnw flyway:migrate -Dflyway.configFiles=./flyway/flyway-pro.conf --batch-mode -q \
 && ./mvnw -DskipTests package --batch-mode -q

# --- Estágio 2: imagem final enxuta ---
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --no-create-home apiuser
COPY --from=build /app/target/api-regime-geral.jar ./api-regime-geral.jar
COPY --from=build /app/calculadora/db ./calculadora/db
USER apiuser
ENV SPRING_PROFILES_ACTIVE=offline \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC"
EXPOSE 8080
# PORT é definida pelo Cloud Run; CORS_ORIGENS vem de variável de ambiente
ENTRYPOINT ["java", "-jar", "api-regime-geral.jar"]
