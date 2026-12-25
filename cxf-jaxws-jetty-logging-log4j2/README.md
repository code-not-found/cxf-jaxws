# Apache CXF Logging with Log4j 2 Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/cxf-jaxws-jetty-logging-log4j2/)._

This guide walks you through the process of logging the SOAP messages of an [Apache CXF](https://cxf.apache.org/) web service with [SLF4J](https://www.slf4j.org/) and [Log4j 2](https://logging.apache.org/log4j/2.x/), without Spring Boot: the messages go to a log file of their own, which rolls over every day.

## What You Will Build

You will add message logging to the Hello World web application of the [Apache CXF Contract First Example](../cxf-jaxws-jetty-xml-config/README.md): a WAR with a Spring XML configuration that runs on Jetty. The CXF logging feature logs every request and response of the endpoint, and Log4j 2 writes them to `soap-messages.log`. An integration test calls the service on Jetty and checks the log file.

## What You Need

* About 8 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the Jetty Maven plugin runs the WAR.

This tutorial is the Log4j 2 version of the [Apache CXF Logging with Logback Example](../cxf-jaxws-jetty-logging-logback/README.md). The code, the Spring XML files and the tests are the same: only the logging framework differs. That tutorial explains the logging feature on the CXF bus, and the [Apache CXF Contract First Example](../cxf-jaxws-jetty-xml-config/README.md) explains the WAR and the tests. Only what is new is explained here.

> [!TIP]
> If you want to learn more about Apache CXF, head over to the [Apache CXF tutorials page](../README.md).

## How CXF Logs

CXF logs through SLF4J when SLF4J is on the classpath: both its own log messages and the SOAP messages of the `LoggingFeature`. SLF4J is only an API. Here the `log4j-slf4j2-impl` bridge passes its messages on to Log4j 2, which writes them.

```mermaid
flowchart TD
    A[SOAP request] --> B[CXFServlet]
    B --> C[LoggingFeature on the CXF bus]
    C -->|org.apache.cxf.services.* loggers| D[SLF4J]
    D -->|log4j-slf4j2-impl| E[Log4j 2]
    E -->|SOAP_MESSAGES appender| F[soap-messages.log]
    E -->|CONSOLE appender| G[console: everything else]
```

## General Project Overview

Tools used:

* Apache CXF 4.2
* Spring Framework 7.1
* Jetty 12.1
* SLF4J 2.0
* Log4j 2.26
* JUnit 6.1
* AssertJ 3.27
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
cxf-jaxws-jetty-logging-log4j2
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src
    ├── main
    │   ├── java/com/codenotfound
    │   │   ├── client
    │   │   │   └── HelloWorldClient.java
    │   │   └── endpoint
    │   │       └── HelloWorldImpl.java
    │   ├── resources
    │   │   ├── client.properties
    │   │   ├── log4j2.xml
    │   │   ├── spring
    │   │   │   ├── client-context.xml
    │   │   │   └── endpoint-context.xml
    │   │   └── wsdl
    │   │       └── helloworld.wsdl
    │   └── webapp/WEB-INF
    │       └── web.xml
    └── test
        ├── java/com/codenotfound
        │   ├── HelloWorldIT.java
        │   └── client
        │       └── HelloWorldClientTest.java
        └── resources
            └── log4j2-test.xml
```

## Maven Setup

The `pom.xml` is the one of the Logback example, with Log4j 2 instead of Logback. Three Log4j 2 artifacts replace `logback-classic`:

```xml
    <!-- passes the SLF4J log messages on to Log4j 2 -->
    <dependency>
      <groupId>org.apache.logging.log4j</groupId>
      <artifactId>log4j-slf4j2-impl</artifactId>
      <version>${log4j2.version}</version>
    </dependency>
    <dependency>
      <groupId>org.apache.logging.log4j</groupId>
      <artifactId>log4j-core</artifactId>
      <version>${log4j2.version}</version>
    </dependency>
    <!-- starts and stops Log4j together with the web application -->
    <dependency>
      <groupId>org.apache.logging.log4j</groupId>
      <artifactId>log4j-jakarta-web</artifactId>
      <version>${log4j2.version}</version>
      <scope>runtime</scope>
    </dependency>
```

* `log4j-slf4j2-impl` is the SLF4J 2 provider of Log4j 2: it sends the SLF4J log messages of CXF and of our own classes to Log4j 2. (Spring logs through Apache Commons Logging, which uses the Log4j 2 API directly when it finds it on the classpath.)
* `log4j-core` is the implementation of Log4j 2: the appenders, the layouts and the configuration.
* `log4j-jakarta-web` ties Log4j to the lifecycle of the web application: it registers itself with a `ServletContainerInitializer`, so `web.xml` doesn't change. It starts Log4j when the application starts, and stops it (closing the log files) when the application stops, instead of with a JVM shutdown hook. See [Integrating with web applications](https://logging.apache.org/log4j/2.x/jakarta.html#log4j-jakarta-web) in the Log4j manual.

Like in the Logback example, the Jetty plugin sets the `LOG_DIR` system property for the folder of the log file, and the Failsafe plugin passes the location of the log file to the integration test:

```xml
        <artifactId>jetty-ee11-maven-plugin</artifactId>
        <version>${jetty.version}</version>
        <configuration>
          <!-- the folder for the log file with the SOAP messages (see log4j2.xml) -->
          <systemProperties>
            <LOG_DIR>${project.build.directory}/logs</LOG_DIR>
          </systemProperties>
        </configuration>
```

```xml
          <systemPropertyVariables>
            <app.helloworld.address>http://localhost:${jetty.http.port}/codenotfound/ws/helloworld</app.helloworld.address>
            <app.soap-log>${project.build.directory}/logs/soap-messages.log</app.soap-log>
          </systemPropertyVariables>
```

> [!NOTE]
> The Logback examples point the `cxf-codegen-plugin` to `logback.xml` with `additionalJvmArgs`, because Logback without a configuration logs everything in the JVM of wsdl2java. Log4j 2 without a configuration only logs errors, so this `pom.xml` doesn't need that.

## Configure Log4j 2

Log4j 2 reads `log4j2.xml` from the classpath, so it goes in `src/main/resources`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<Configuration>

  <Properties>
    <!-- the folder of the log file: the LOG_DIR system property or environment variable, else 'logs' -->
    <Property name="logDir">${sys:LOG_DIR:-${env:LOG_DIR:-logs}}</Property>
  </Properties>

  <Appenders>
    <Console name="CONSOLE">
      <PatternLayout pattern="%d{HH:mm:ss.SSS} %-5level [%thread] %logger{1.} - %msg%n" />
    </Console>

    <!-- a file of its own for the SOAP messages, with a new file every day -->
    <RollingFile name="SOAP_MESSAGES" fileName="${logDir}/soap-messages.log"
      filePattern="${logDir}/soap-messages.%d{yyyy-MM-dd}.log">
      <PatternLayout pattern="%d{HH:mm:ss.SSS} %-5level [%thread] %logger - %msg%n" />
      <TimeBasedTriggeringPolicy />
      <DefaultRolloverStrategy>
        <!-- deletes the files that are older than 30 days -->
        <Delete basePath="${logDir}">
          <IfFileName glob="soap-messages.*.log" />
          <IfLastModified age="P30D" />
        </Delete>
      </DefaultRolloverStrategy>
    </RollingFile>
  </Appenders>

  <Loggers>
    <Logger name="com.codenotfound" level="INFO" />

    <!-- the CXF logging feature logs the SOAP messages at INFO level; additivity="false" keeps them
      out of the console -->
    <Logger name="org.apache.cxf.services" level="INFO" additivity="false">
      <AppenderRef ref="SOAP_MESSAGES" />
    </Logger>

    <Root level="WARN">
      <AppenderRef ref="CONSOLE" />
    </Root>
  </Loggers>

</Configuration>
```

* `${sys:LOG_DIR:-${env:LOG_DIR:-logs}}` takes the `LOG_DIR` system property. Without it, it takes the `LOG_DIR` environment variable, and without that `logs`, relative to the working directory of the server. See [Property substitution](https://logging.apache.org/log4j/2.x/manual/configuration.html#property-substitution).
* `%logger{1.}` in the console pattern shortens the package names to their first letter: `c.c.c.HelloWorldClient`.
* The `SOAP_MESSAGES` appender writes to `soap-messages.log`. The [`TimeBasedTriggeringPolicy`](https://logging.apache.org/log4j/2.x/manual/appenders/rolling-file.html#TimeBasedTriggeringPolicy) rolls over when the smallest unit of the date in `filePattern` changes, here the day: at the first message after midnight, the file is renamed to `soap-messages.<date>.log`.
* The [`Delete` action](https://logging.apache.org/log4j/2.x/manual/appenders/rolling-file.html#DeleteAction) of the `DefaultRolloverStrategy` removes the old files at every rollover: those that match `soap-messages.*.log` and were last changed more than 30 days ago. The old version of this example had `<DefaultRolloverStrategy max="30" />` instead, but `max` only limits the `%i` counter in `filePattern`. With only a date, as here, you need a `Delete` action.
* The `org.apache.cxf.services` logger, the parent of the loggers of the logging feature, sends its messages to that appender. Normally a message also goes to the appenders of the parent loggers, up to the root logger and so the console. `additivity="false"` stops that, so the SOAP messages only end up in the file.
* Everything else goes to the console: our own classes from `INFO` level, the rest from `WARN`.

The tests use `src/test/resources/log4j2-test.xml`: Log4j 2 [looks for](https://logging.apache.org/log4j/2.x/manual/configuration.html#automatic-configuration) `log4j2-test.xml` before `log4j2.xml`. It only logs to the console, so that the JVMs of the tests don't write to the log file of the web application:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<Configuration>

  <!-- the tests only log to the console: the log file is for the web application on Jetty -->
  <Appenders>
    <Console name="CONSOLE">
      <PatternLayout pattern="%d{HH:mm:ss.SSS} %-5level [%thread] %logger{1.} - %msg%n" />
    </Console>
  </Appenders>

  <Loggers>
    <Logger name="com.codenotfound" level="INFO" />

    <Root level="WARN">
      <AppenderRef ref="CONSOLE" />
    </Root>
  </Loggers>

</Configuration>
```

The WAR only contains `log4j2.xml`: the test resources are not packaged.

## Test the Logging

The tests are the same as in the Logback example. The integration test `HelloWorldIT` calls the service in the WAR on Jetty, and then checks that the log file has the request that the endpoint received (`REQ_IN`) and the response that it sent (`RESP_OUT`):

```java
    assertThat(helloWorldClient.sayHello("John", "Doe")).isEqualTo("Hello John Doe!");

    // the web application logged the request and the response in a file of their own
    assertThat(SOAP_LOG).content()
        .contains("HelloWorld_PortType.REQ_IN", "<firstName>John</firstName>")
        .contains("HelloWorld_PortType.RESP_OUT", "<greeting>Hello John Doe!</greeting>");
```

Run the tests with `./mvnw verify`. The console only shows our own log lines (the Jetty startup lines are the same as in the contract first example):

```text
[INFO] Running com.codenotfound.HelloWorldIT
05:13:17.209 INFO  [main] c.c.c.HelloWorldClient - Client sending person[firstName=John,lastName=Doe]
05:13:17.556 INFO  [qtp275701220-88] c.c.e.HelloWorldImpl - Endpoint received person[firstName=John,lastName=Doe]
05:13:17.556 INFO  [qtp275701220-88] c.c.e.HelloWorldImpl - Endpoint sending greeting='Hello John Doe!'
05:13:17.629 INFO  [main] c.c.c.HelloWorldClient - Client received greeting='Hello John Doe!'
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.561 s -- in com.codenotfound.HelloWorldIT
```

The SOAP messages are in `target/logs/soap-messages.log`:

```text
05:13:17.546 INFO  [qtp275701220-88] org.apache.cxf.services.HelloWorld_PortType.REQ_IN - REQ_IN
    Address: http://localhost:58333/codenotfound/ws/helloworld
    HttpMethod: POST
    Content-Type: text/xml; charset=utf-8
    ExchangeId: e867c69a-3cc7-4f62-887b-f343bf2f5daf
    ServiceName: HelloWorld_Service
    PortName: HelloWorld_Port
    PortTypeName: HelloWorld_PortType
    Headers: {SOAPAction="http://codenotfound.com/services/helloworld/sayHello", Accept=*/*, User-Agent=Apache-CXF/4.2.5, connection=Upgrade, HTTP2-Settings, content-type=text/xml; charset=utf-8, Host=localhost:58333, HTTP2-Settings=AAEAAEAAAAIAAAAAAAMAAAAAAAQBAAAAAAUAAEAAAAYABgAA, Content-Length=226, Upgrade=h2c}
    Payload: <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
  <soap:Body>
    <person xmlns="http://codenotfound.com/types/helloworld">
      <firstName>John</firstName>
      <lastName>Doe</lastName>
    </person>
  </soap:Body>
</soap:Envelope>


05:13:17.570 INFO  [qtp275701220-88] org.apache.cxf.services.HelloWorld_PortType.RESP_OUT - RESP_OUT
    Address: http://localhost:58333/codenotfound/ws/helloworld
    Content-Type: text/xml
    ResponseCode: 200
    ExchangeId: e867c69a-3cc7-4f62-887b-f343bf2f5daf
    ServiceName: HelloWorld_Service
    PortName: HelloWorld_Port
    PortTypeName: HelloWorld_PortType
    Headers: {Server=Jetty(12.1.16), Date=Wed, 16 Dec 2026 04:13:17 GMT, Content-Type=text/xml;charset=utf-8}
    Payload: <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
  <soap:Body>
    <greeting xmlns="http://codenotfound.com/types/helloworld">
      <greeting>Hello John Doe!</greeting>
    </greeting>
  </soap:Body>
</soap:Envelope>
```

## Run the Web Service

Start the web application with `./mvnw jetty:run` and call it, for example with the `curl` command of the contract first example. The messages appear in `target/logs/soap-messages.log`. On a real server, set the `LOG_DIR` environment variable or system property to the folder for the log files.

## Summary

You logged the SOAP messages of a CXF web service with Log4j 2: the logging feature on the CXF bus logs them through SLF4J, the `log4j-slf4j2-impl` bridge passes them to Log4j 2, and a rolling file appender writes them to a log file of their own that rolls over every day and keeps 30 days.

Next: secure the web service with a user name and password in the [Apache CXF Basic Authentication Example](../cxf-jaxws-basic-authentication/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/cxf-jaxws/issues).
