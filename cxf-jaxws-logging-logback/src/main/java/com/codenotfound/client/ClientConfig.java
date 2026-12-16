package com.codenotfound.client;

import org.apache.cxf.ext.logging.LoggingInInterceptor;
import org.apache.cxf.ext.logging.LoggingOutInterceptor;
import org.apache.cxf.jaxws.JaxWsProxyFactoryBean;
import org.example.ticketagent_wsdl11.TicketAgent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClientConfig {

  @Bean
  public TicketAgent ticketAgentProxy(@Value("${app.ticketagent.address}") String address) {
    JaxWsProxyFactoryBean jaxWsProxyFactoryBean = new JaxWsProxyFactoryBean();
    jaxWsProxyFactoryBean.setServiceClass(TicketAgent.class);
    jaxWsProxyFactoryBean.setAddress(address);

    // logs the requests that the client sends
    jaxWsProxyFactoryBean.getOutInterceptors().add(new LoggingOutInterceptor());
    // logs the responses that the client receives
    jaxWsProxyFactoryBean.getInInterceptors().add(new LoggingInInterceptor());
    // logs the faults that the client receives: they go through a chain of their own
    jaxWsProxyFactoryBean.getInFaultInterceptors().add(new LoggingInInterceptor());

    return jaxWsProxyFactoryBean.create(TicketAgent.class);
  }
}
