# Apache CXF Logging with Logback Example

_This tutorial is also on [codenotfound.com](https://codenotfound.com/blog/cxf-jaxws-jetty-logging-logback/)._

This guide walks you through the process of logging the SOAP messages of an [Apache CXF](https://cxf.apache.org/) web service with [SLF4J](https://www.slf4j.org/) and [Logback](https://logback.qos.ch/), without Spring Boot: the messages go to a log file of their own, which rolls over every day.

## What You Will Build

You will add message logging to the Hello World web application of the [Apache CXF Contract First Example](../cxf-jaxws-jetty-xml-config/README.md): a WAR with a Spring XML configuration that runs on Jetty. The CXF logging feature logs every request and response of the endpoint, and Logback writes them to `soap-messages.log`. An integration test calls the service on Jetty and checks the log file.

## What You Need

* About 8 minutes to read
* A favorite text editor or IDE
* A JDK, version 17 or later. The example uses Java 25.
* Nothing else: the Maven wrapper downloads Maven for you, and the Jetty Maven plugin runs the WAR.

This tutorial builds on the [Apache CXF Contract First Example](../cxf-jaxws-jetty-xml-config/README.md), which explains the WAR, the Spring XML files and the tests. The [Apache CXF Logging Example](../cxf-jaxws-logging-logback/README.md) explains the logging interceptors and feature of CXF, and the logger names. Only what is new is explained here.

> [!TIP]
> If you want to learn more about Apache CXF, head over to the [Apache CXF tutorials page](../README.md).

## How CXF Logs

CXF logs through SLF4J when SLF4J is on the classpath: both its own log messages and the SOAP messages of the `LoggingFeature`. SLF4J is only an API: the logging framework behind it does the work. Here that is Logback, through the `logback-classic` dependency.

> [!NOTE]
> The old version of this example had a `META-INF/cxf/org.apache.cxf.Logger` file, to make CXF log through SLF4J. CXF 4 finds SLF4J by itself, so that file is no longer needed.

```mermaid
flowchart TD
    A[SOAP request] --> B[CXFServlet]
    B --> C[LoggingFeature on the CXF bus]
    C -->|org.apache.cxf.services.* loggers| D[SLF4J]
    D --> E[Logback]
    E -->|SOAP_MESSAGES appender| F[soap-messages.log]
    E -->|CONSOLE appender| G[console: everything else]
```

## General Project Overview

Tools used:

* Apache CXF 4.2
* Spring Framework 7.1
* Jetty 12.1
* SLF4J 2.0
* Logback 1.6
* JUnit 6.1
* AssertJ 3.27
* Java 25
* Maven 3.10 (provided by the Maven wrapper)

The project has the following directory structure:

```text
cxf-jaxws-jetty-logging-logback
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
    │   │   ├── logback.xml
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
            └── logback-test.xml
```

## Maven Setup

The `pom.xml` is the one of the contract first example with three additions. The first is the dependency with the `LoggingFeature`:

```xml
    <!-- the LoggingFeature -->
    <dependency>
      <groupId>org.apache.cxf</groupId>
      <artifactId>cxf-rt-features-logging</artifactId>
      <version>${cxf.version}</version>
    </dependency>
```

The second is a `LOG_DIR` system property for Jetty, which `logback.xml` uses as the folder of the log file. Jetty runs in the Maven process, so the property is set there, for `./mvnw jetty:run` and for the integration test:

```xml
        <artifactId>jetty-ee11-maven-plugin</artifactId>
        <version>${jetty.version}</version>
        <configuration>
          <!-- the folder for the log file with the SOAP messages (see logback.xml) -->
          <systemProperties>
            <LOG_DIR>${project.build.directory}/logs</LOG_DIR>
          </systemProperties>
        </configuration>
```

The third is the location of that log file, which the Failsafe plugin passes to the integration test:

```xml
          <systemPropertyVariables>
            <app.helloworld.address>http://localhost:${jetty.http.port}/codenotfound/ws/helloworld</app.helloworld.address>
            <app.soap-log>${project.build.directory}/logs/soap-messages.log</app.soap-log>
          </systemPropertyVariables>
```

## Add the Logging Feature to the Bus

In Spring XML, the `cxf:bus` element of the CXF core namespace configures the CXF bus. A feature in its `cxf:features` applies to every endpoint (and client) on that bus, so you don't have to repeat it for each service. `src/main/resources/spring/endpoint-context.xml`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<beans xmlns="http://www.springframework.org/schema/beans"
  xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  xmlns:cxf="http://cxf.apache.org/core"
  xmlns:jaxws="http://cxf.apache.org/jaxws"
  xsi:schemaLocation="
    http://www.springframework.org/schema/beans https://www.springframework.org/schema/beans/spring-beans.xsd
    http://cxf.apache.org/core http://cxf.apache.org/schemas/core.xsd
    http://cxf.apache.org/jaxws http://cxf.apache.org/schemas/jaxws.xsd">

  <!-- the CXF bus and the transports, shared by all endpoints -->
  <import resource="classpath:META-INF/cxf/cxf.xml" />

  <!-- logs the messages of every endpoint on the bus -->
  <cxf:bus>
    <cxf:features>
      <bean class="org.apache.cxf.ext.logging.LoggingFeature">
        <!-- indents the XML of the SOAP messages -->
        <property name="prettyLogging" value="true" />
      </bean>
    </cxf:features>
  </cxf:bus>

  <!-- publishes HelloWorldImpl at <CXFServlet path>/helloworld -->
  <jaxws:endpoint id="helloWorldEndpoint"
    implementor="com.codenotfound.endpoint.HelloWorldImpl" address="/helloworld" />

</beans>
```

To log only one endpoint, put the feature in a `<jaxws:features>` element inside its `<jaxws:endpoint>` instead.

## Configure Logback

Logback reads `logback.xml` from the classpath, so it goes in `src/main/resources`:

```xml
<configuration>

  <!-- the folder of the log file: the LOG_DIR system property or environment variable, else 'logs' -->
  <variable name="logDir" value="${LOG_DIR:-logs}" />

  <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
    <encoder>
      <pattern>%d{HH:mm:ss.SSS} %-5level [%thread] %logger{36} - %msg%n</pattern>
    </encoder>
  </appender>

  <!-- a file of its own for the SOAP messages, with a new file every day -->
  <appender name="SOAP_MESSAGES" class="ch.qos.logback.core.rolling.RollingFileAppender">
    <file>${logDir}/soap-messages.log</file>
    <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
      <fileNamePattern>${logDir}/soap-messages.%d{yyyy-MM-dd}.log</fileNamePattern>
      <maxHistory>30</maxHistory>
    </rollingPolicy>
    <encoder>
      <pattern>%d{HH:mm:ss.SSS} %-5level [%thread] %logger - %msg%n</pattern>
    </encoder>
  </appender>

  <logger name="com.codenotfound" level="INFO" />

  <!-- the CXF logging feature logs the SOAP messages at INFO level; additivity="false" keeps them
    out of the console -->
  <logger name="org.apache.cxf.services" level="INFO" additivity="false">
    <appender-ref ref="SOAP_MESSAGES" />
  </logger>

  <root level="WARN">
    <appender-ref ref="CONSOLE" />
  </root>

</configuration>
```

* `${LOG_DIR:-logs}` takes the value of `LOG_DIR` from the system properties or the environment variables, and falls back to `logs`, relative to the working directory of the server.
* The `SOAP_MESSAGES` appender writes to `soap-messages.log`. The `TimeBasedRollingPolicy` (see the [Logback appenders documentation](https://logback.qos.ch/manual/appenders.html)) starts a new file every day: at the first message after midnight, it renames the file to `soap-messages.<date>.log`. It keeps the files of the last 30 days.
* The `org.apache.cxf.services` logger, the parent of the loggers of the logging feature, sends its messages to that appender. Normally a message also goes to the appenders of the parent loggers, up to the root logger and so the console. `additivity="false"` stops that, so the SOAP messages only end up in the file.
* Everything else goes to the console: our own classes from `INFO` level, the rest from `WARN`.

The tests use `src/test/resources/logback-test.xml`, which Logback prefers over `logback.xml` when both are on the classpath. It only logs to the console, so that the JVMs of the tests don't write to the log file of the web application:

```xml
<configuration>

  <!-- the tests only log to the console: the log file is for the web application on Jetty -->
  <appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
    <encoder>
      <pattern>%d{HH:mm:ss.SSS} %-5level [%thread] %logger{36} - %msg%n</pattern>
    </encoder>
  </appender>

  <logger name="com.codenotfound" level="INFO" />

  <root level="WARN">
    <appender-ref ref="CONSOLE" />
  </root>

</configuration>
```

The WAR only contains `logback.xml`: the test resources are not packaged.

## Test the Logging

The unit test `HelloWorldClientTest` is the same as in the contract first example. The integration test `HelloWorldIT` calls the service in the WAR on Jetty, and then checks that the log file has the request that the endpoint received (`REQ_IN`) and the response that it sent (`RESP_OUT`):

```java
package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.codenotfound.client.HelloWorldClient;

// runs against the WAR on Jetty; the Failsafe plugin passes its address, and the location of the
// log file with the SOAP messages, as system properties
@SpringJUnitConfig(locations = "classpath:spring/client-context.xml")
class HelloWorldIT {

  private static final Path SOAP_LOG = Path.of(System.getProperty("app.soap-log"));

  @Autowired
  private HelloWorldClient helloWorldClient;

  @Test
  void testSayHello() {
    assertThat(helloWorldClient.sayHello("John", "Doe")).isEqualTo("Hello John Doe!");

    // the web application logged the request and the response in a file of their own
    assertThat(SOAP_LOG).content()
        .contains("HelloWorld_PortType.REQ_IN", "<firstName>John</firstName>")
        .contains("HelloWorld_PortType.RESP_OUT", "<greeting>Hello John Doe!</greeting>");
  }
}
```

Run the tests with `./mvnw verify`. The console only shows our own log lines (the Jetty startup lines are the same as in the contract first example):

```text
[INFO] Running com.codenotfound.HelloWorldIT
22:12:33.623 INFO  [main] c.c.client.HelloWorldClient - Client sending person[firstName=John,lastName=Doe]
22:12:34.043 INFO  [qtp1792068931-78] c.c.endpoint.HelloWorldImpl - Endpoint received person[firstName=John,lastName=Doe]
22:12:34.044 INFO  [qtp1792068931-78] c.c.endpoint.HelloWorldImpl - Endpoint sending greeting='Hello John Doe!'
22:12:34.109 INFO  [main] c.c.client.HelloWorldClient - Client received greeting='Hello John Doe!'
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.522 s -- in com.codenotfound.HelloWorldIT
```

The SOAP messages are in `target/logs/soap-messages.log`:

```text
22:12:34.037 INFO  [qtp1792068931-78] org.apache.cxf.services.HelloWorld_PortType.REQ_IN - REQ_IN
    Address: http://localhost:59688/codenotfound/ws/helloworld
    HttpMethod: POST
    Content-Type: text/xml; charset=utf-8
    ExchangeId: 225458d1-f377-4bd5-baac-c77778e4e2d9
    ServiceName: HelloWorld_Service
    PortName: HelloWorld_Port
    PortTypeName: HelloWorld_PortType
    Headers: {SOAPAction="http://codenotfound.com/services/helloworld/sayHello", Accept=*/*, User-Agent=Apache-CXF/4.2.5, connection=Upgrade, HTTP2-Settings, content-type=text/xml; charset=utf-8, Host=localhost:59688, HTTP2-Settings=AAEAAEAAAAIAAAAAAAMAAAAAAAQBAAAAAAUAAEAAAAYABgAA, Content-Length=226, Upgrade=h2c}
    Payload: <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
  <soap:Body>
    <person xmlns="http://codenotfound.com/types/helloworld">
      <firstName>John</firstName>
      <lastName>Doe</lastName>
    </person>
  </soap:Body>
</soap:Envelope>


22:12:34.064 INFO  [qtp1792068931-78] org.apache.cxf.services.HelloWorld_PortType.RESP_OUT - RESP_OUT
    Address: http://localhost:59688/codenotfound/ws/helloworld
    Content-Type: text/xml
    ResponseCode: 200
    ExchangeId: 225458d1-f377-4bd5-baac-c77778e4e2d9
    ServiceName: HelloWorld_Service
    PortName: HelloWorld_Port
    PortTypeName: HelloWorld_PortType
    Headers: {Server=Jetty(12.1.16), Date=Tue, 15 Dec 2026 21:12:33 GMT, Content-Type=text/xml;charset=utf-8}
    Payload: <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
  <soap:Body>
    <greeting xmlns="http://codenotfound.com/types/helloworld">
      <greeting>Hello John Doe!</greeting>
    </greeting>
  </soap:Body>
</soap:Envelope>
```

The logger name is `org.apache.cxf.services.<port type>.<type>`, here with the `HelloWorld_PortType` of the WSDL. Unlike the Spring Boot example, the client doesn't log here: the logging feature is on the bus of the web application.

## Run the Web Service

Start the web application with `./mvnw jetty:run` and call it, for example with the `curl` command of the contract first example. The messages appear in `target/logs/soap-messages.log`. On a real server, set the `LOG_DIR` environment variable or system property to the folder for the log files.

## Summary

You logged the SOAP messages of a CXF web service without Spring Boot: the logging feature on the CXF bus logs them through SLF4J, and Logback writes them to a log file of their own that rolls over every day.

Next: do the same with Log4j 2 instead of Logback, in the [Apache CXF Logging with Log4j 2 Example](../cxf-jaxws-jetty-logging-log4j2/README.md).

If you found this sample useful or have a question you would like to ask, [open an issue or start a discussion on GitHub](https://github.com/code-not-found/cxf-jaxws/issues).
