package mz.co.zelaurbana;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.dto.CreateCategoryRequest;
import mz.co.zelaurbana.dto.CreateResponsibleEntityRequest;
import mz.co.zelaurbana.dto.CreateUserRequest;
import mz.co.zelaurbana.dto.DerivationRequest;
import mz.co.zelaurbana.dto.DerivationResponse;
import mz.co.zelaurbana.dto.ResponsibleEntityResponse;
import mz.co.zelaurbana.dto.RoleRequest;
import mz.co.zelaurbana.dto.RoleResponse;
import mz.co.zelaurbana.dto.ScopeRequest;
import mz.co.zelaurbana.dto.TeamRequest;
import mz.co.zelaurbana.dto.TeamResponse;
import mz.co.zelaurbana.entity.Category;
import mz.co.zelaurbana.entity.Occurrence;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.repository.DerivationRepository;
import mz.co.zelaurbana.repository.DerivationScopeRepository;
import mz.co.zelaurbana.repository.NeighborhoodRepository;
import mz.co.zelaurbana.repository.OccurrenceAssignmentRepository;
import mz.co.zelaurbana.repository.OccurrenceRepository;
import mz.co.zelaurbana.repository.PermissionRepository;
import mz.co.zelaurbana.repository.ProvinceRepository;
import mz.co.zelaurbana.repository.ResponsibleEntityRepository;
import mz.co.zelaurbana.repository.RoleRepository;
import mz.co.zelaurbana.repository.StatusHistoryRepository;
import mz.co.zelaurbana.repository.TeamAssignmentRepository;
import mz.co.zelaurbana.repository.UserRepository;
import mz.co.zelaurbana.service.AccessService;
import mz.co.zelaurbana.service.AuthService;
import mz.co.zelaurbana.service.CategoryService;
import mz.co.zelaurbana.service.DerivationService;
import mz.co.zelaurbana.service.LocationResolutionService;
import mz.co.zelaurbana.service.OccurrenceAssignmentService;
import mz.co.zelaurbana.service.OccurrenceEligibilityService;
import mz.co.zelaurbana.service.OccurrenceService;
import mz.co.zelaurbana.service.ResponsibleEntityService;
import mz.co.zelaurbana.service.RoleService;
import mz.co.zelaurbana.service.SeedService;
import mz.co.zelaurbana.service.TeamService;
import mz.co.zelaurbana.service.TerritoryService;
import mz.co.zelaurbana.service.UserService;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@Transactional
public abstract class InstitutionalIntegrationTest {

    @Autowired protected UserService userService;
    @Autowired protected RoleService roleService;
    @Autowired protected ResponsibleEntityService responsibleEntityService;
    @Autowired protected DerivationService derivationService;
    @Autowired protected TeamService teamService;
    @Autowired protected CategoryService categoryService;
    @Autowired protected OccurrenceService occurrenceService;
    @Autowired protected OccurrenceAssignmentService assignmentService;
    @Autowired protected OccurrenceEligibilityService eligibilityService;
    @Autowired protected TerritoryService territoryService;
    @Autowired protected AccessService accessService;
    @Autowired protected AuthService authService;
    @Autowired protected LocationResolutionService locationResolutionService;

    @Autowired protected UserRepository userRepository;
    @Autowired protected RoleRepository roleRepository;
    @Autowired protected PermissionRepository permissionRepository;
    @Autowired protected ResponsibleEntityRepository responsibleEntityRepository;
    @Autowired protected DerivationRepository derivationRepository;
    @Autowired protected DerivationScopeRepository derivationScopeRepository;
    @Autowired protected NeighborhoodRepository neighborhoodRepository;
    @Autowired protected ProvinceRepository provinceRepository;
    @Autowired protected OccurrenceRepository occurrenceRepository;
    @Autowired protected OccurrenceAssignmentRepository assignmentRepository;
    @Autowired protected TeamAssignmentRepository teamAssignmentRepository;
    @Autowired protected StatusHistoryRepository statusHistoryRepository;
    @Autowired protected JdbcTemplate jdbcTemplate;

    protected Long adminId;
    protected Geo geo;
    protected int sequence;

    @BeforeEach
    void loadBaseData() {
        adminId = userRepository.findByEmail(SeedService.SUPER_ADMIN_EMAIL)
                .map(User::getUserId)
                .orElseThrow();
        geo = loadGeo();
        sequence = 0;
    }

    protected Geo loadGeo() {
        Integer provinceId = jdbcTemplate.queryForObject(
                "select province_id from province where code = '10'", Integer.class);
        Long districtId = longValue("select district_id from district where source_id = '1001'");
        Long otherDistrictId = longValue("select district_id from district where source_id = '1002'");
        Long infulenePostId = longValue(
                "select administrative_post_id from administrative_post where source_id = '100102'");
        Long machavaPostId = longValue(
                "select administrative_post_id from administrative_post where source_id = '100103'");

        NeighborhoodPoint maio = neighborhood("BAI-0001");
        NeighborhoodPoint bunhica = neighborhood("BAI-0077");
        return new Geo(provinceId, districtId, otherDistrictId, infulenePostId, machavaPostId,
                maio.neighborhoodId(), maio.administrativePostId(), maio.latitude(), maio.longitude(),
                bunhica.neighborhoodId(), bunhica.administrativePostId(),
                bunhica.latitude(), bunhica.longitude());
    }

    private NeighborhoodPoint neighborhood(String sourceId) {
        return jdbcTemplate.queryForObject(
                """
                select neighborhood_id, administrative_post_id,
                       ST_Y(ST_PointOnSurface(geometry)) as latitude,
                       ST_X(ST_PointOnSurface(geometry)) as longitude
                from neighborhood where source_id = ?
                """,
                (rs, rowNum) -> new NeighborhoodPoint(
                        rs.getLong("neighborhood_id"),
                        rs.getObject("administrative_post_id", Long.class),
                        rs.getDouble("latitude"),
                        rs.getDouble("longitude")),
                sourceId);
    }

    private Long longValue(String sql) {
        return jdbcTemplate.queryForObject(sql, Long.class);
    }

    protected Category createCategory(String name) {
        return categoryService.createCategory(adminId,
                new CreateCategoryRequest(name, "Categoria de teste"));
    }

    protected List<Long> permissionIds(String... names) {
        return Arrays.stream(names)
                .map(name -> permissionRepository.findByName(name).orElseThrow().getPermissionId())
                .toList();
    }

    protected RoleResponse createGlobalRole(String name, String... permissions) {
        return roleService.createGlobalRole(adminId,
                new RoleRequest(name, "Role de teste", permissionIds(permissions)));
    }

    protected User createUser(String email, Long roleId, Long responsibleId,
            Long derivationId, Long teamId) {
        return userService.createUser(adminId, new CreateUserRequest(
                "Nome",
                "Teste",
                email,
                "840000000",
                "Password1",
                roleId,
                responsibleId,
                derivationId,
                teamId,
                true));
    }

    protected User createHeadUser(String name) {
        String id = nextName("head");
        RoleResponse headRole = createGlobalRole("HEAD_" + id, new String[0]);
        return createUser(id + "@teste.mz", headRole.id(), null, null, null);
    }

    protected EntitySetup createEntity(String name, Long categoryId, ScopeRequest scope) {
        User head = createHeadUser(name);
        String id = nextName("entity");
        ResponsibleEntityResponse entity = responsibleEntityService.create(adminId,
                new CreateResponsibleEntityRequest(
                        name,
                        "840000000",
                        id + "@teste.mz",
                        List.of(categoryId),
                        head.getUserId()));
        ResponsibleEntityResponse withScope = responsibleEntityService.addScope(
                adminId, entity.id(), scope);
        return new EntitySetup(entity.id(), head.getUserId(), withScope);
    }

    protected RoleResponse createEntityRole(Long entityId, Long headUserId,
            String name, String... permissions) {
        return roleService.createEntityRole(headUserId, entityId,
                new RoleRequest(name, "Role de entidade de teste", permissionIds(permissions)));
    }

    protected User createEntityUser(Long headUserId, Long entityId, String name,
            Long roleId, Long derivationId, Long teamId) {
        String unique = nextName("user");
        return userService.createUser(headUserId, new CreateUserRequest(
                "Membro",
                name,
                unique + "@teste.mz",
                "840000000",
                "Password1",
                roleId,
                entityId,
                derivationId,
                teamId,
                true));
    }

    protected DerivationResponse createDerivation(Long entityId, Long headUserId, String name) {
        return derivationService.create(headUserId, entityId,
                new DerivationRequest(name, "Derivação de teste", null));
    }

    protected TeamResponse createTeam(Long derivationId, Long headUserId, String name) {
        return teamService.create(headUserId, derivationId,
                new TeamRequest(name, "Equipa de teste"));
    }

    protected Occurrence createOccurrenceAt(Category category, boolean atBunhica) {
        double latitude = atBunhica ? geo.bunhicaLatitude() : geo.maioLatitude();
        double longitude = atBunhica ? geo.bunhicaLongitude() : geo.maioLongitude();
        Occurrence occurrence = occurrenceService.createOccurrence(adminId,
                new mz.co.zelaurbana.dto.CreateOccurrenceRequest(
                        "Ocorrência de teste",
                        "Descrição da ocorrência de teste",
                        null,
                        category.getCategoryId(),
                        latitude,
                        longitude));
        assertNotNull(occurrence.getOccurrenceId());
        return occurrence;
    }

    protected String nextName(String base) {
        sequence++;
        return base + sequence;
    }

    protected ScopeRequest districtScope(Long districtId) {
        return new ScopeRequest(null, districtId, null, null);
    }

    protected ScopeRequest postScope(Long postId) {
        return new ScopeRequest(null, null, postId, null);
    }

    protected ScopeRequest neighborhoodScope(Long neighborhoodId) {
        return new ScopeRequest(null, null, null, neighborhoodId);
    }

    protected record Geo(
            Integer provinceId,
            Long districtId,
            Long otherDistrictId,
            Long infulenePostId,
            Long machavaPostId,
            Long maioNeighborhoodId,
            Long maioPostId,
            double maioLatitude,
            double maioLongitude,
            Long bunhicaNeighborhoodId,
            Long bunhicaPostId,
            double bunhicaLatitude,
            double bunhicaLongitude) {
    }

    protected record NeighborhoodPoint(
            Long neighborhoodId,
            Long administrativePostId,
            double latitude,
            double longitude) {
    }

    protected record EntitySetup(Long id, Long headUserId, ResponsibleEntityResponse response) {
    }
}
