package mz.co.zelaurbana.dto;

import java.util.List;

public record DerivationScopeBatchResponse(
        DerivationResponse derivation,
        int added,
        List<ScopeConflict> conflicts) {
}
