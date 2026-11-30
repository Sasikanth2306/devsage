package com.devsage.feedback;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {

    Optional<Feedback> findByMessageIdAndUserId(Long messageId, Long userId);

    long countByRating(int rating);

    @Query("select f from Feedback f join fetch f.message m where f.rating = -1 order by f.createdAt desc")
    List<Feedback> findRecentNegative(Limit limit);

    @Query("select f.reason as reason, count(f) as total from Feedback f where f.rating = -1 and f.reason is not null group by f.reason")
    List<ReasonCount> countNegativeByReason();

    interface ReasonCount {
        Feedback.Reason getReason();
        long getTotal();
    }

    @Query("select f.message.id, f.rating from Feedback f where f.user.id = :userId and f.message.id in :ids")
    List<Object[]> findRatings(@Param("userId") Long userId, @Param("ids") Collection<Long> ids);

    default Map<Long, Integer> ratingsByUser(Long userId, Collection<Long> messageIds) {
        if (messageIds.isEmpty()) return Map.of();
        return findRatings(userId, messageIds).stream()
                .collect(Collectors.toMap(r -> (Long) r[0], r -> ((Number) r[1]).intValue()));
    }
}
