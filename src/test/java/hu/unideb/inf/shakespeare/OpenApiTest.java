package hu.unideb.inf.shakespeare;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Tests of the OpenAPI description (springdoc-openapi) and of Swagger UI. */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiTest {

    private static final String ACT = "$.paths['/plays/{play}/acts/{act}']";

    private static final String ACT_QUERY = ACT + ".query";

    private static final String BOOKMARK_ACT = "$.paths['/plays/{play}/acts/{act}/bookmark'].post";

    private static final String BOOKMARK = "$.paths['/users/{user}/bookmarks/{id}']";

    @Autowired
    private MockMvc mvc;

    @Test
    void openApiDescription() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.openapi").value("3.2.0"))
                .andExpect(jsonPath("$.info.title").value("RESTful Shakespeare"))
                .andExpect(jsonPath("$.paths['/plays'].get").exists())
                .andExpect(jsonPath(ACT + ".get").exists())
                .andExpect(jsonPath(ACT + ".get.parameters[*].name", containsInAnyOrder("play", "act")));
    }

    /** Swagger UI shows the tags (the groups of operations) in this order. */
    @Test
    void tagOrder() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags[*].name",
                        contains("play-controller", "query-controller", "bookmark-controller")));
    }

    /** The descriptions come from the Javadoc comments of the controllers. */
    @Test
    void descriptions() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(ACT + ".get.summary").value(startsWith("Returns an act of a play")))
                .andExpect(jsonPath(ACT + ".get.description").value(containsString("<code>item</code> links")))
                .andExpect(jsonPath(ACT + ".get.parameters[?(@.name == 'act')].description",
                        hasItem(containsString("the number of the act"))))
                .andExpect(jsonPath(ACT + ".get.responses['200'].description",
                        containsString("<code>ACT</code>")))
                .andExpect(jsonPath("$.tags[?(@.name == 'play-controller')].description",
                        hasItem(containsString("<code>Link</code> header fields"))));
    }

    @Test
    void queryOperations() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(ACT_QUERY + ".operationId").value("queryAct"))
                .andExpect(jsonPath(ACT_QUERY + ".tags[0]").value("query-controller"))
                .andExpect(jsonPath(ACT_QUERY + ".summary")
                        .value(startsWith("Evaluates an XPath expression with an act as the context item")))
                .andExpect(jsonPath(ACT_QUERY + ".parameters[*].name", containsInAnyOrder("play", "act")))
                .andExpect(jsonPath(ACT_QUERY + ".requestBody.description").value("an XPath 1.0 expression"))
                .andExpect(jsonPath(ACT_QUERY + ".requestBody.content['text/plain']").exists())
                .andExpect(jsonPath(ACT_QUERY + ".responses['422']").exists())
                .andExpect(jsonPath("$.tags[?(@.name == 'query-controller')].description",
                        hasItem(containsString("<code>r:results</code>"))))
                // /plays does not support QUERY:
                .andExpect(jsonPath("$.paths['/plays'].query").doesNotExist());
    }

    @Test
    void bookmarkOperations() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(BOOKMARK_ACT + ".summary").value("Bookmarks an act for the authenticated user"))
                .andExpect(jsonPath(BOOKMARK_ACT + ".tags[0]").value("bookmark-controller"))
                .andExpect(jsonPath(BOOKMARK_ACT + ".requestBody.description").value(containsString("a note")))
                // @ResponseStatus(HttpStatus.CREATED), with Location added by OpenApiConfig:
                .andExpect(jsonPath(BOOKMARK_ACT + ".responses['201'].description").value("the new bookmark"))
                .andExpect(jsonPath(BOOKMARK_ACT + ".responses['201'].headers.Location.description").exists())
                .andExpect(jsonPath(BOOKMARK_ACT + ".responses['400']").exists())
                .andExpect(jsonPath(BOOKMARK_ACT + ".responses['401']").exists())
                .andExpect(jsonPath(BOOKMARK_ACT + ".responses['404']").exists())
                .andExpect(jsonPath(BOOKMARK_ACT + ".responses['415']").exists())
                .andExpect(jsonPath(BOOKMARK + ".put.responses['204']").exists())
                .andExpect(jsonPath(BOOKMARK + ".put.responses['403']").exists())
                .andExpect(jsonPath(BOOKMARK + ".delete.responses['204']").exists())
                .andExpect(jsonPath("$.tags[?(@.name == 'bookmark-controller')].description",
                        hasItem(containsString("bookmarks of the users"))));
    }

    @Test
    void authentication() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"))
                .andExpect(jsonPath(BOOKMARK_ACT + ".security[0].basicAuth").isArray())
                .andExpect(jsonPath(BOOKMARK + ".get.security[0].basicAuth").isArray())
                // Reading the plays is public:
                .andExpect(jsonPath(ACT + ".get.security").doesNotExist())
                .andExpect(jsonPath(ACT + ".get.responses['401']").doesNotExist())
                .andExpect(jsonPath(ACT + ".get.responses['200'].headers.Link").exists());
    }

    @Test
    void swaggerUiGetsItsOwnContentSecurityPolicy() throws Exception {
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy",
                        containsString("style-src 'self' 'unsafe-inline'")));
        mvc.perform(get("/plays"))
                .andExpect(header().string("Content-Security-Policy",
                        "default-src 'none'; frame-ancestors 'none'"));
    }

}
