package com.devsage.incident;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface IncidentRepository extends JpaRepository<Incident, Long> {

    /** Incidents whose latest version is not yet in the knowledge base (e.g. the embedding call failed). */
    List<Incident> findTop20ByIndexedAtIsNullOrderByUpdatedAtAsc();

    @Query("""
           select i from Incident i join fetch i.createdBy u
           where (:status is null or i.status = :status)
             and (:admin = true
                  or i.visibility = com.devsage.security.Visibility.ORGANIZATION
                  or u.id = :userId
                  or (i.visibility = com.devsage.security.Visibility.TEAM and i.team = :team))
           order by i.createdAt desc
           """)
    List<Incident> findVisible(@Param("userId") Long userId, @Param("team") String team,
                               @Param("admin") boolean admin, @Param("status") Incident.Status status);
}
