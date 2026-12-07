package com.shrutabodha.backend.ping;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

//this starts a mini Spring that loads only web layer and only this controller. no db, no tomcat so no need of postgres and it starts fast.
@WebMvcTest(PingController.class)
class PingControllerWebMvcTest {

    //fake browser. It sends requests straight into Spring without a real network.
    @Autowired
    private MockMvcTester mvc;

    @Test
    void getPingReturnsPong(){
        //Act+Assert
        //sends a pretend GET /ping
        //hasStatusOk checks that HTTP status is 200
        //hasBodyTextEqualTo("pong") checks that the response body is pong.
        assertThat(mvc.get().uri("/ping"))
                .hasStatusOk()
                .hasBodyTextEqualTo("pong");
    }
}
