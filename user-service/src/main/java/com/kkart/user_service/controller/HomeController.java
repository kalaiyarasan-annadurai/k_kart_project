package com.kkart.user_service.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {

	  @GetMapping("/")
	  public String home() {
		  return "Vanakam da mapla";
	  }
	  @GetMapping("/test")
	  public String test() {
		  return "You wanted to be a ........";
	  }
	  @GetMapping("/error?continue")
	  public String errorPage() {
		  return "You made some mistake man";
	  
      }
}
