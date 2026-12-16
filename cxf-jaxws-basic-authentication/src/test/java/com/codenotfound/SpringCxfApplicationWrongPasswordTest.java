package com.codenotfound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.xml.ws.WebServiceException;

import org.apache.cxf.transport.http.HTTPException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.TestSocketUtils;

import com.codenotfound.client.TicketAgentClient;

// the client sends a different password than the one the server expects; CXF also logs the
// failed call, with its stack trace, as a warning: hide it to keep the test output readable
@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT,
    properties = {"app.ticketagent.password=wrong",
        "logging.level.org.apache.cxf.phase.PhaseInterceptorChain=ERROR"})
class SpringCxfApplicationWrongPasswordTest {

  private static final int PORT = TestSocketUtils.findAvailableTcpPort();

  @DynamicPropertySource
  static void serverPort(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
  }

  @Autowired
  private TicketAgentClient ticketAgentClient;

  @Test
  void testListFlightsWithWrongPassword() {
    // the server answers with HTTP status 401, which the proxy throws as a WebServiceException
    assertThatThrownBy(() -> ticketAgentClient.listFlights())
        .isInstanceOf(WebServiceException.class).cause()
        .isInstanceOfSatisfying(HTTPException.class,
            e -> assertThat(e.getResponseCode()).isEqualTo(401));
  }
}
