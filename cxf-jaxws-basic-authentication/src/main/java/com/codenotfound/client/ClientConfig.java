package com.codenotfound.client;

import org.apache.cxf.jaxws.JaxWsProxyFactoryBean;
import org.example.ticketagent_wsdl11.TicketAgent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClientConfig {

  @Bean
  public TicketAgent ticketAgentProxy(@Value("${app.ticketagent.address}") String address,
      @Value("${app.ticketagent.username}") String username,
      @Value("${app.ticketagent.password}") String password) {
    JaxWsProxyFactoryBean jaxWsProxyFactoryBean = new JaxWsProxyFactoryBean();
    jaxWsProxyFactoryBean.setServiceClass(TicketAgent.class);
    jaxWsProxyFactoryBean.setAddress(address);
    // the proxy sends these credentials with every request, with HTTP basic authentication
    jaxWsProxyFactoryBean.setUsername(username);
    jaxWsProxyFactoryBean.setPassword(password);

    return jaxWsProxyFactoryBean.create(TicketAgent.class);
  }
}
