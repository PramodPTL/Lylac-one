FROM eclipse-temurin:25-jre
RUN mkdir /opt/app
RUN mkdir /files
COPY target/lylac-one.jar /opt/app
COPY ./files /files
CMD ["java", "-jar", "/opt/app/lylac-one.jar"]