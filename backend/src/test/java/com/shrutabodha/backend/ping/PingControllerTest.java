package com.shrutabodha.backend.ping;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PingControllerTest {

    @Test
    void returnsPong(){
        //Arrange - set things up - put the ingredients on the counter
        PingController controller = new PingController();

        //Act - call the thing you're testing - cook
        String result = controller.ping();

        //Assert - check the result - taste it
        assertThat(result).isEqualTo("pung");
    }

}
