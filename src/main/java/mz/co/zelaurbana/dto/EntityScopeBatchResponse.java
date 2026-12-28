package mz.co.zelaurbana.dto;

import java.util.List;

public record EntityScopeBatchResponse(
        ResponsibleEntityResponse entity,
        int added,
        List<ScopeConflict> conflicts) {
}
