package com.devsage.document;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface DocumentRepository extends JpaRepository<Document, Long> {

    Optional<Document> findByOwnerIdAndSha256(Long ownerId, String sha256);

    boolean existsBySha256AndIdNot(String sha256, Long id);

    /** Same visibility rule as the retrieval filter, so the document list never shows what search would hide. */
    @Query("""
           select d from Document d join fetch d.owner o
           where :admin = true
              or d.visibility = com.devsage.security.Visibility.ORGANIZATION
              or o.id = :userId
              or (d.visibility = com.devsage.security.Visibility.TEAM and d.team = :team)
           order by d.createdAt desc
           """)
    List<Document> findVisible(@Param("userId") Long userId, @Param("team") String team, @Param("admin") boolean admin);

    long countByStatus(DocumentStatus status);

    /**
     * Claims a document for processing. Returns 1 only for the caller that won the race, so a document is never
     * processed twice even if the sweeper and the upload event fire together.
     */
    @Modifying(clearAutomatically = true)
    @Query("""
           update Document d set d.status = com.devsage.document.DocumentStatus.PROCESSING,
                  d.processingStartedAt = :now, d.updatedAt = :now
           where d.id = :id and d.status = com.devsage.document.DocumentStatus.PENDING
           """)
    int claim(@Param("id") Long id, @Param("now") Instant now);

    @Query("""
           select d.id from Document d
           where d.status = com.devsage.document.DocumentStatus.PENDING
             and (d.nextAttemptAt is null or d.nextAttemptAt <= :now)
           order by d.createdAt
           """)
    List<Long> findDue(@Param("now") Instant now, org.springframework.data.domain.Limit limit);

    /** Puts jobs whose worker died (e.g. a restart mid-processing) back in the queue. */
    @Modifying
    @Query("""
           update Document d set d.status = com.devsage.document.DocumentStatus.PENDING, d.updatedAt = :now
           where d.status = com.devsage.document.DocumentStatus.PROCESSING and d.processingStartedAt < :staleBefore
           """)
    int requeueStale(@Param("staleBefore") Instant staleBefore, @Param("now") Instant now);
}
