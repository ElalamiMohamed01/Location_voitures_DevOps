package ma.emsi.location.car;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CarControllerTest {
    private final CarService service = mock(CarService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new CarController(service)).build();

    @Test void ignoresServerManagedFields() throws Exception {
        when(service.create(any(Car.class))).thenAnswer(call -> call.getArgument(0));
        mvc.perform(post("/api/cars").contentType(MediaType.APPLICATION_JSON).content("""
            {"brand":"Dacia","model":"Logan","registration":"123-A-1","dailyRate":300,
             "id":42,"available":false}
            """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").doesNotExist())
            .andExpect(jsonPath("$.available").value(true))
            .andExpect(jsonPath("$.registration").value("123-A-1"));
    }

    @Test void rejectsInvalidDailyRateBeforeSaving() throws Exception {
        mvc.perform(post("/api/cars").contentType(MediaType.APPLICATION_JSON).content("""
            {"brand":"Dacia","model":"Logan","registration":"123-A-1","dailyRate":0}
            """))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
