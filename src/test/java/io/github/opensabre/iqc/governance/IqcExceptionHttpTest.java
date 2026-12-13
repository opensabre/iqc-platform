package io.github.opensabre.iqc.governance;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.opensabre.iqc.conversation.ConversationImportService;
import io.github.opensabre.iqc.conversation.ConversationMetadata;
import io.github.opensabre.iqc.conversation.dao.ConversationMapper;
import io.github.opensabre.iqc.conversation.dao.ConversationMessageMapper;
import io.github.opensabre.iqc.shared.IqcDataScope;
import io.github.opensabre.webmvc.exception.DefaultWebMvcExceptionHandlerAdvice;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IqcExceptionHttpTest {
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ErrorController())
            .setControllerAdvice(new IqcExceptionHandlerAdvice(), new DefaultWebMvcExceptionHandlerAdvice())
            .build();

    @Test
    void preservesBusinessStateCode() throws Exception {
        mvc.perform(get("/business"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(IqcErrorType.INVALID_STATE.getCode()));
    }

    @Test
    void importSerializationFailureUsesFrameworkHttp500() throws Exception {
        mvc.perform(get("/infrastructure"))
                .andExpect(status().isInternalServerError())
                .andExpect(result -> assertThat(result.getResolvedException())
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessage("会话标签序列化失败")
                        .hasCauseInstanceOf(JsonProcessingException.class))
                .andExpect(jsonPath("$.mesg").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("会话标签序列化失败"))));
    }

    @RestController
    static class ErrorController {
        @GetMapping("/business")
        void business() {
            throw IqcException.invalidState("wrong state");
        }

        @GetMapping("/infrastructure")
        void infrastructure() throws JsonProcessingException {
            var tags = List.of("test");
            var mapper = mock(ObjectMapper.class);
            when(mapper.writeValueAsString(tags)).thenThrow(new JsonProcessingException("serialization failed") { });
            var service = new ConversationImportService(mock(ConversationMapper.class),
                    mock(ConversationMessageMapper.class), mock(IqcDataScope.class), mapper);
            var metadata = new ConversationMetadata(null, null, null, null, null, null,
                    null, null, null, null, null, tags);
            service.persist("sample.txt", "fingerprint", null, null, "FILE", null, metadata);
        }
    }
}
