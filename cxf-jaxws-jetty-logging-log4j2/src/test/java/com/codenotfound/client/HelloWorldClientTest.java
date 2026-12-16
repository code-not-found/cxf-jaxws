package com.codenotfound.client;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.xml.ws.Endpoint;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.util.TestSocketUtils;

import com.codenotfound.endpoint.HelloWorldImpl;

@SpringJUnitConfig(locations = "classpath:spring/client-context.xml")
class HelloWorldClientTest {

  private static final String ADDRESS =
      "http://localhost:" + TestSocketUtils.findAvailableTcpPort() + "/codenotfound/ws/helloworld";

  private static Endpoint endpoint;

  @Autowired
  private HelloWorldClient helloWorldClient;

  @DynamicPropertySource
  static void helloWorldAddress(DynamicPropertyRegistry registry) {
    registry.add("app.helloworld.address", () -> ADDRESS);
  }

  @BeforeAll
  static void publishEndpoint() {
    // the standard JAX-WS API: CXF publishes the endpoint on an embedded Jetty server
    endpoint = Endpoint.publish(ADDRESS, new HelloWorldImpl());
  }

  @AfterAll
  static void stopEndpoint() {
    endpoint.stop();
  }

  @Test
  void testSayHello() {
    assertThat(helloWorldClient.sayHello("Jane", "Doe")).isEqualTo("Hello Jane Doe!");
  }
}
