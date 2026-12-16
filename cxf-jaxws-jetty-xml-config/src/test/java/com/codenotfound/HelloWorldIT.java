package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.web.client.RestClient;

import com.codenotfound.client.HelloWorldClient;

// runs against the WAR on Jetty; the Failsafe plugin passes its address as a system property
@SpringJUnitConfig(locations = "classpath:spring/client-context.xml")
class HelloWorldIT {

  @Autowired
  private HelloWorldClient helloWorldClient;

  @Value("${app.helloworld.address}")
  private String address;

  @Test
  void testSayHello() {
    assertThat(helloWorldClient.sayHello("John", "Doe")).isEqualTo("Hello John Doe!");
  }

  @Test
  void testWsdlIsExposed() {
    String wsdl = RestClient.create().get().uri(address + "?wsdl").retrieve().body(String.class);

    assertThat(wsdl).contains("<wsdl:service name=\"HelloWorld_Service\">")
        .contains("<soap:address location=\"" + address + "\"/>");
  }
}
