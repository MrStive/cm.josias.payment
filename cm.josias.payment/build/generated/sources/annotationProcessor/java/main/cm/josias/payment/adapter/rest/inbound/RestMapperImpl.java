package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoUpdateDTO;
import cm.josias.payment.application.usecase.CreateDemoUseCase;
import cm.josias.payment.application.usecase.UpdateDemoUseCase;
import cm.josias.payment.application.views.DemoView;
import java.util.UUID;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-12-23T13:13:43+0100",
    comments = "version: 1.6.3, compiler: IncrementalProcessingEnvironment from gradle-java-compiler-worker-9.5.1.jar, environment: Java 25 (Eclipse Adoptium)"
)
@Component
public class RestMapperImpl implements RestMapper {

    @Override
    public CreateDemoUseCase.Command toCommand(DemoCreateDTO demoCreateDTO) {
        if ( demoCreateDTO == null ) {
            return null;
        }

        String name = null;
        String description = null;

        name = demoCreateDTO.getName();
        description = demoCreateDTO.getDescription();

        CreateDemoUseCase.Command command = new CreateDemoUseCase.Command( name, description );

        return command;
    }

    @Override
    public UpdateDemoUseCase.Command toCommand(UUID demoId, DemoUpdateDTO dto) {
        if ( demoId == null && dto == null ) {
            return null;
        }

        String name = null;
        String description = null;
        if ( dto != null ) {
            name = dto.getName();
            description = dto.getDescription();
        }
        UUID demoId1 = null;
        demoId1 = demoId;

        UpdateDemoUseCase.Command command = new UpdateDemoUseCase.Command( demoId1, name, description );

        return command;
    }

    @Override
    public DemoDTO fromDomain(DemoView value) {
        if ( value == null ) {
            return null;
        }

        DemoDTO demoDTO = new DemoDTO();

        demoDTO.setId( value.getDemoId() );
        demoDTO.setName( value.getName() );
        demoDTO.setReference( value.getReference() );
        demoDTO.setDescription( value.getDescription() );

        return demoDTO;
    }
}
