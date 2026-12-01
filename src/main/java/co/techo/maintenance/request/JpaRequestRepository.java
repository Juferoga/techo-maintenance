package co.techo.maintenance.request;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class JpaRequestRepository implements RequestRepository {

    private final EntityManager entities;

    public JpaRequestRepository(EntityManager entities) {
        this.entities = entities;
    }

    @Override
    public void add(MaintenanceRequest request) {
        entities.persist(request);
    }

    @Override
    public Optional<MaintenanceRequest> findById(UUID id) {
        return Optional.ofNullable(entities.find(MaintenanceRequest.class, id));
    }

    @Override
    public Page<MaintenanceRequest> search(RequestFilter filter, PageRequest page) {
        long total = count(filter);
        if (page.offset() >= total) {
            return Page.of(List.of(), page, total);
        }
        CriteriaBuilder builder = entities.getCriteriaBuilder();
        CriteriaQuery<MaintenanceRequest> query = builder.createQuery(MaintenanceRequest.class);
        Root<MaintenanceRequest> root = query.from(MaintenanceRequest.class);
        query.select(root)
                .where(predicates(builder, root, filter))
                .orderBy(builder.desc(root.get("createdAt")), builder.asc(root.get("id")));
        List<MaintenanceRequest> items = entities.createQuery(query)
                .setFirstResult(Math.toIntExact(page.offset()))
                .setMaxResults(page.size())
                .getResultList();
        return Page.of(items, page, total);
    }

    private long count(RequestFilter filter) {
        CriteriaBuilder builder = entities.getCriteriaBuilder();
        CriteriaQuery<Long> query = builder.createQuery(Long.class);
        Root<MaintenanceRequest> root = query.from(MaintenanceRequest.class);
        query.select(builder.count(root)).where(predicates(builder, root, filter));
        return entities.createQuery(query).getSingleResult();
    }

    private static Predicate[] predicates(
            CriteriaBuilder builder, Root<MaintenanceRequest> root, RequestFilter filter) {
        List<Predicate> predicates = new ArrayList<>();
        addEquality(predicates, builder, root, "tenantUserId", filter.tenantUserId());
        addEquality(predicates, builder, root, "ownerUserId", filter.ownerUserId());
        addEquality(predicates, builder, root, "technicianUserId", filter.technicianUserId());
        addEquality(predicates, builder, root, "unitId", filter.unitId());
        addEquality(predicates, builder, root, "status", filter.status());
        return predicates.toArray(Predicate[]::new);
    }

    private static void addEquality(
            List<Predicate> predicates,
            CriteriaBuilder builder,
            Root<MaintenanceRequest> root,
            String attribute,
            Object expected) {
        if (expected != null) {
            predicates.add(builder.equal(root.get(attribute), expected));
        }
    }
}
