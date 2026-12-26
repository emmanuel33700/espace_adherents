package fr.espaceadh.utilitaire.model;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.assertThat;

class PhotoModelTest {
    @Test void photoFlagIsReadOnly() throws Exception {
        var mapper = new JsonMapper();
        for (Class<?> type : java.util.List.of(ParticipantsEvenement.class, InscritsMailingListe.class)) {
            Object member = mapper.readValue("{\"id\":137,\"hasPhotoProfil\":true}", type);
            String json = mapper.writeValueAsString(member);
            assertThat(json).contains("\"id\":137", "\"hasPhotoProfil\":false").doesNotContain("lienPhotoProfil");
            type.getMethod("setHasPhotoProfil", boolean.class).invoke(member, true);
            assertThat(mapper.writeValueAsString(member)).contains("\"hasPhotoProfil\":true");
        }
    }
}
