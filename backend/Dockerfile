# Imagen del backend para Render (o cualquier servidor con Docker).
# Probar en local:  docker build -t tiendabarrio-api backend

# 1) Compilar con Maven (las pruebas se corren aparte con ./mvnw test, porque necesitan Docker)
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw
COPY src src
RUN ./mvnw -B -q package -DskipTests

# 2) Imagen liviana solo con el JRE
FROM eclipse-temurin:21-jre
WORKDIR /app
# El programa no corre como root: si alguien lo comprometiera, no tendría el contenedor completo.
RUN groupadd --system app && useradd --system --gid app --home-dir /app --shell /usr/sbin/nologin app \
    && chown app:app /app
COPY --from=build --chown=app:app /app/target/*.jar app.jar
USER app

# El plan gratis de Render trae 512 MB y poca CPU: que Java use hasta el 75 %, un recolector sencillo
# y solo el primer nivel del compilador JIT (arranca bastante más rápido; para una tienda alcanza).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"
EXPOSE 8080

# Render entrega la base como DB_HOST/DB_PORT/DB_NAME (ver render.yaml); aquí se arma la URL JDBC.
# Si ya viene SPRING_DATASOURCE_URL, se respeta.
ENTRYPOINT ["sh", "-c", "if [ -z \"$SPRING_DATASOURCE_URL\" ] && [ -n \"$DB_HOST\" ]; then export SPRING_DATASOURCE_URL=\"jdbc:postgresql://$DB_HOST:${DB_PORT:-5432}/$DB_NAME\"; fi; exec java -jar app.jar"]
