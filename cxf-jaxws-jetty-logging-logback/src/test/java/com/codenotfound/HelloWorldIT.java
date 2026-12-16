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
