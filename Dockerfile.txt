
FROM tomcat:11.0.29-jdk17-temurin

ENV CATALINA_HOME=/usr/local/tomcat
ENV JAVA_OPTS="-Xms128m -Xmx512m -Djava.awt.headless=true"

WORKDIR /app

# Copy application source and web resources
COPY src/main/java /app/src
COPY WebContent /app/WebContent

# Compile Java source files against Tomcat and bundled libraries
RUN mkdir -p /app/classes && \
    javac --release 17 -encoding UTF-8 \
    -cp "$CATALINA_HOME/lib/servlet-api.jar:/app/WebContent/WEB-INF/lib/*" \
    -d /app/classes \
    $(find /app/src -name "*.java") && \
    mkdir -p "$CATALINA_HOME/webapps/ROOT" && \
    cp -r /app/WebContent/. "$CATALINA_HOME/webapps/ROOT/" && \
    rm -rf "$CATALINA_HOME/webapps/ROOT/WEB-INF/classes" && \
    mkdir -p "$CATALINA_HOME/webapps/ROOT/WEB-INF/classes" && \
    cp -r /app/classes/. "$CATALINA_HOME/webapps/ROOT/WEB-INF/classes/"

# Render provides its HTTP port through PORT
EXPOSE 10000

CMD ["sh", "-c", "sed -i \"0,/port=\\\"8080\\\"/s//port=\\\"${PORT:-10000}\\\"/\" $CATALINA_HOME/conf/server.xml && catalina.sh run"]
