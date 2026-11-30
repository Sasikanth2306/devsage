package com.devsage.seed;

import com.devsage.config.DevSageProperties;
import com.devsage.document.DocumentRepository;
import com.devsage.document.DocumentService;
import com.devsage.incident.Incident;
import com.devsage.incident.IncidentDtos.CreateIncidentRequest;
import com.devsage.incident.IncidentDtos.UpdateIncidentRequest;
import com.devsage.incident.IncidentRepository;
import com.devsage.incident.IncidentService;
import com.devsage.security.AuthUser;
import com.devsage.security.Visibility;
import com.devsage.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;
import java.util.List;

/**
 * Loads realistic sample runbooks and resolved incidents on first start (when devsage.bootstrap.seed-sample-data is
 * true), so the demo and the evaluation dataset work out of the box.
 */
@Component
@Order(2)
public class SampleDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleDataSeeder.class);

    record SeedIncident(String title, String service, Incident.Severity severity, String errorMessage,
                        String symptoms, String rootCause, String resolution) {}

    private final DevSageProperties props;
    private final UserRepository users;
    private final DocumentRepository documents;
    private final DocumentService documentService;
    private final IncidentRepository incidents;
    private final IncidentService incidentService;
    private final JsonMapper json;

    public SampleDataSeeder(DevSageProperties props, UserRepository users, DocumentRepository documents,
                            DocumentService documentService, IncidentRepository incidents,
                            IncidentService incidentService, JsonMapper json) {
        this.props = props;
        this.users = users;
        this.documents = documents;
        this.documentService = documentService;
        this.incidents = incidents;
        this.incidentService = incidentService;
        this.json = json;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!props.bootstrap().seedSampleData()) return;
        var admin = users.findByUsername(props.bootstrap().adminUsername()).orElse(null);
        if (admin == null) {
            log.warn("Sample data needs the bootstrap admin; set DEVSAGE_ADMIN_PASSWORD");
            return;
        }
        AuthUser me = new AuthUser(admin.getId(), admin.getUsername(), admin.getRole(), admin.getTeam());

        if (documents.count() == 0) {
            Resource[] files = new PathMatchingResourcePatternResolver().getResources("classpath:sample-data/*.md");
            for (Resource r : files) {
                String title = firstHeading(r);
                documentService.upload(me, r.getFilename(), r.getContentAsByteArray(), title, Visibility.ORGANIZATION, null);
            }
            log.info("Queued {} sample documents for ingestion", files.length);
        }

        if (incidents.count() == 0) {
            List<SeedIncident> seed;
            try (InputStream in = getClass().getResourceAsStream("/sample-data/incidents.json")) {
                seed = json.readValue(in, new TypeReference<>() {});
            }
            for (SeedIncident s : seed) {
                var created = incidentService.create(me, new CreateIncidentRequest(s.title(), s.service(), s.severity(),
                        s.errorMessage(), s.symptoms(), Visibility.ORGANIZATION, null));
                incidentService.update(me, created.id(), new UpdateIncidentRequest(null, null, null, null,
                        s.rootCause(), s.resolution()));
                incidentService.update(me, created.id(), new UpdateIncidentRequest(null, null,
                        Incident.Status.RESOLVED, null, null, null));
            }
            log.info("Seeded {} resolved incidents", seed.size());
        }
    }

    private static String firstHeading(Resource r) throws java.io.IOException {
        return r.getContentAsString(java.nio.charset.StandardCharsets.UTF_8).lines()
                .filter(l -> l.startsWith("# ")).map(l -> l.substring(2).strip()).findFirst().orElse(null);
    }
}
