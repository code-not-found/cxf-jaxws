package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import com.codenotfound.client.TicketAgentClient;

@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT)
@ExtendWith(OutputCaptureExtension.class)
class SpringCxfApplicationTest {

  // a free port instead of 8080, so the test also runs when something else uses port 8080
  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private TicketAgentClient ticketAgentClient;

  @Test
  void testListFlights(CapturedOutput output) {
    assertThat(ticketAgentClient.listFlights()).containsExactly(BigInteger.valueOf(101));

    // the endpoint knows who called it
    assertThat(output).contains("Endpoint called by user=codenotfound");
  }

  @Test
  void testWsdlNeedsCredentials() {
    // Spring Security also protects the WSDL: without credentials, the server answers with a 401
    assertThatThrownBy(() -> RestClient.create().get()
        .uri("http://localhost:" + PORT + "/codenotfound/ws/ticketagent?wsdl").retrieve()
        .toBodilessEntity())
        .isInstanceOfSatisfying(HttpClientErrorException.Unauthorized.class,
            e -> assertThat(e.getResponseHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE))
                .startsWith("Basic"));
  }
}
