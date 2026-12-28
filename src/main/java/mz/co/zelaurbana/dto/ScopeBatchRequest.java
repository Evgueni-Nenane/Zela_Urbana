package mz.co.zelaurbana.dto;

import java.util.List;

public record ScopeBatchRequest(List<ScopeRequest> scopes) {
}
