package cm.josias.payment.adapter.persistence.jpa.outbound;

import cm.josias.payment.domain.demo.Demo;
import cm.josias.payment.domain.demo.DemoDescription;
import cm.josias.payment.domain.demo.DemoId;
import cm.josias.payment.domain.demo.DemoName;
import cm.josias.payment.domain.demo.DemoReference;
import java.util.UUID;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-12-23T13:13:42+0100",
    comments = "version: 1.6.3, compiler: IncrementalProcessingEnvironment from gradle-java-compiler-worker-9.5.1.jar, environment: Java 25 (Eclipse Adoptium)"
)
@Component
public class JpaMapperImpl implements JpaMapper {

    @Override
    public DemoJpa fromDomain(Demo demo) {
        if ( demo == null ) {
            return null;
        }

        DemoJpa demoJpa = new DemoJpa();

        demoJpa.setId( demoIdValue( demo ) );
        demoJpa.setName( demoNameValue( demo ) );
        demoJpa.setReference( demoReferenceValue( demo ) );
        demoJpa.setDescription( demoDescriptionValue( demo ) );

        return demoJpa;
    }

    private UUID demoIdValue(Demo demo) {
        DemoId id = demo.getId();
        if ( id == null ) {
            return null;
        }
        return id.value();
    }

    private String demoNameValue(Demo demo) {
        DemoName name = demo.getName();
        if ( name == null ) {
            return null;
        }
        return name.value();
    }

    private String demoReferenceValue(Demo demo) {
        DemoReference reference = demo.getReference();
        if ( reference == null ) {
            return null;
        }
        return reference.value();
    }

    private String demoDescriptionValue(Demo demo) {
        DemoDescription description = demo.getDescription();
        if ( description == null ) {
            return null;
        }
        return description.value();
    }
}
