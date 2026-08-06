package com.paraizo.gerenciado_financeiro.controllers;


import com.paraizo.gerenciado_financeiro.domain.user.User;
import com.paraizo.gerenciado_financeiro.services.UsersService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/hello-world")

public class UsersController {

    @Autowired
    private UsersService UserService;

    @GetMapping
    public String helloworld(){
        return UsersService.helloWorld("Paraizo");
    }

    @PostMapping("/{id}")
    public String helloworldPost(@PathVariable("id") String id,@RequestParam(value = "filter", defaultValue = "nenhum") String filter, @RequestBody User body){
        return "Hello World " + body.getName() + " " + id;
    }
}
