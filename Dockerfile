FROM eclipse-temurin:17-jdk

WORKDIR /app

COPY Main.java .
COPY index.html .

RUN javac Main.java

EXPOSE 8080

CMD ["java", "Main"]