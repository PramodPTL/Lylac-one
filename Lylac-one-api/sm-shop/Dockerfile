FROM eclipse-temurin:25-jre
RUN mkdir /opt/app
RUN mkdir /files
COPY target/shopizer.jar /opt/app
COPY ./files /files
CMD ["java", "-jar", "/opt/app/shopizer.jar"]