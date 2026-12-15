# Apache CXF JAX-WS Tutorials

[![Build](https://github.com/code-not-found/cxf-jaxws/actions/workflows/build.yml/badge.svg)](https://github.com/code-not-found/cxf-jaxws/actions/workflows/build.yml)
[![CodeQL](https://github.com/code-not-found/cxf-jaxws/actions/workflows/codeql.yml/badge.svg)](https://github.com/code-not-found/cxf-jaxws/actions/workflows/codeql.yml)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=code-not-found_cxf-jaxws&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=code-not-found_cxf-jaxws)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=code-not-found_cxf-jaxws&metric=coverage)](https://sonarcloud.io/summary/new_code?id=code-not-found_cxf-jaxws)
[![MIT licensed](https://img.shields.io/badge/license-MIT-blue.svg)](./LICENSE)

Hands-on tutorials that get you up and running with [Apache CXF](https://cxf.apache.org/) and JAX-WS (Jakarta XML Web Services) in record time.

Every tutorial is a **self-contained Maven project** with detailed explanations, working source code and tests that prove it works. The explanation lives in the `README.md` of each folder, right next to the code it describes. Everything is built and tested on every change with **Apache CXF 4.2**, **Spring Boot 4.2** and **Java 25**.

## What is Apache CXF?

Apache CXF is an open source services framework from the [Apache Software Foundation](https://www.apache.org/). It implements the JAX-WS API, so you build [SOAP](https://en.wikipedia.org/wiki/SOAP) web services and clients from plain Java classes, or generate them from a WSDL (contract first). CXF runs on its own with an embedded Jetty server, in any servlet container, and in Spring Boot through the `cxf-spring-boot-starter-jaxws` starter.

## Tutorials

The tutorials are ordered as a learning path. If you are new to Apache CXF, start at the top.

_Would you like to see another tutorial? [Open an issue](https://github.com/code-not-found/cxf-jaxws/issues)._

### Basics

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Apache CXF Spring Boot Example](cxf-jaxws-spring-boot/README.md) | Generate the code from a WSDL and publish a SOAP endpoint and client with the CXF Spring Boot starter | Being updated |
| [Apache CXF Contract First Example](cxf-jaxws-jetty-xml-config/README.md) | Do the same without Spring Boot: a WAR with a Spring XML configuration, deployed on Jetty | Being updated |

### SOAP Headers

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Apache CXF SOAP Header Example](cxf-jaxws-soap-header/README.md) | Add an implicit SOAP header (defined only in the binding) and read it in the endpoint | Being updated |
| [Apache CXF Explicit SOAP Header Example](cxf-jaxws-soap-header-explicit/README.md) | Add an explicit SOAP header (part of the port type) and read it in the endpoint | Being updated |

### Logging

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Apache CXF Logging Example](cxf-jaxws-logging-logback/README.md) | Log the SOAP request, response and fault messages with the CXF logging feature in Spring Boot | Being updated |
| [Apache CXF Logging with Logback Example](cxf-jaxws-jetty-logging-logback/README.md) | Log the SOAP messages with SLF4J and Logback, without Spring Boot | Being updated |
| [Apache CXF Logging with Log4j 2 Example](cxf-jaxws-jetty-logging-log4j2/README.md) | Log the SOAP messages with SLF4J and Log4j 2, without Spring Boot | Being updated |

### Transport Security

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Apache CXF Basic Authentication Example](cxf-jaxws-basic-authentication/README.md) | Secure an endpoint with HTTP basic authentication and send the credentials from the client | Being updated |
| [Apache CXF HTTPS Example](cxf-jaxws-https/README.md) | Serve a web service over HTTPS and make the client trust the server certificate | Being updated |

### WS-Security

| Tutorial | What you will learn | Status |
| --- | --- | --- |
| [Apache CXF Digital Signature Example](cxf-jaxws-digital-signature/README.md) | Sign SOAP messages and verify the signature with WS-Security | Being updated |

## Requirements

* A JDK. The tutorials use **Java 25**, a free open source build is available from [Eclipse Temurin](https://adoptium.net/temurin/releases/?version=25). Apache CXF 4.2 and Spring Boot 4 run on Java 17 and higher, so an older JDK works if you change the `java.version` property in the `pom.xml`.
* Nothing else: every project contains the [Maven wrapper](https://maven.apache.org/tools/wrapper/), so you build it with `./mvnw verify` (`mvnw verify` on Windows). Run `./mvnw verify` in the repository root to build all tutorials at once.
* The tests start the web services in an embedded server (Tomcat for Spring Boot, Jetty for the others), so you do not need to install an application server.

## Looking for the old versions?

These tutorials used to target Apache CXF 3, Spring Boot 1.5 and Java 8. That code is still available under the [`legacy` tag](https://github.com/code-not-found/cxf-jaxws/tree/legacy). Two projects there were left out of this version:

* The Log4j 1.x logging example. Log4j 1.x reached its end of life in 2015 and has known vulnerabilities. Use the [Log4j 2 example](cxf-jaxws-jetty-logging-log4j2/README.md) instead.
* The ticket agent example. It was the starting point of the other TicketAgent tutorials, which cover the same WSDL.

## References

* [Apache CXF - Documentation](https://cxf.apache.org/docs/index.html)
* [Apache CXF - Spring Boot Integration](https://cxf.apache.org/docs/springboot.html)
* [Apache CXF - JAX-WS](https://cxf.apache.org/docs/jax-ws.html)
* [GitHub - apache/cxf](https://github.com/apache/cxf)
* [Stack Overflow - Apache CXF Questions](https://stackoverflow.com/questions/tagged/cxf)
