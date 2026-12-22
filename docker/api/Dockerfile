FROM eclipse-temurin:25-jre-alpine
RUN adduser -D -H -u 1000 app
ARG JAR_FILE
COPY --chmod=444 ${JAR_FILE} app.jar
USER app
ENTRYPOINT ["java","-jar","/app.jar"]
