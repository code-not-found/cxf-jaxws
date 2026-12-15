package com.codenotfound.endpoint;

import jakarta.jws.WebService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.codenotfound.services.helloworld.HelloWorldPortType;
import com.codenotfound.types.helloworld.Greeting;
import com.codenotfound.types.helloworld.Person;

@WebService(endpointInterface = "com.codenotfound.services.helloworld.HelloWorldPortType",
    targetNamespace = "http://codenotfound.com/services/helloworld",
    serviceName = "HelloWorld_Service", portName = "HelloWorld_Port",
    wsdlLocation = "classpath:wsdl/helloworld.wsdl")
public class HelloWorldImpl implements HelloWorldPortType {

  private static final Logger LOGGER = LoggerFactory.getLogger(HelloWorldImpl.class);

  @Override
  public Greeting sayHello(Person person) {
    LOGGER.info("Endpoint received person[firstName={},lastName={}]", person.getFirstName(),
        person.getLastName());

    Greeting greeting = new Greeting();
    greeting.setGreeting("Hello " + person.getFirstName() + " " + person.getLastName() + "!");

    LOGGER.info("Endpoint sending greeting='{}'", greeting.getGreeting());
    return greeting;
  }
}
