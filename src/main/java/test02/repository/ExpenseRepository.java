package test02.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import test02.model.Expense;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    /** Expense belonging to {@code property.user}; used to enforce tenant ownership on delete. */
    @EntityGraph(attributePaths = {"property", "property.user"})
    Optional<Expense> findByIdAndProperty_User_Id(Long id, Long userId);

    @EntityGraph(attributePaths = "property")
    List<Expense> findTop50ByPropertyUserIdOrderByDateDescIdDesc(Long userId);

    @EntityGraph(attributePaths = {"property", "property.user"})
    @Query("""
           select e from Expense e
           where e.property.user.id = :userId
             and e.date >= :from and e.date <= :to
           order by e.date asc, e.id asc
           """)
    List<Expense> findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(
            @Param("userId") Long userId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    @Query("""
           select coalesce(sum(e.amount), 0)
           from Expense e
           where e.property.user.id = :userId
             and e.date >= :from and e.date <= :to
           """)
    BigDecimal sumAmountInRange(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
           select e.category, coalesce(sum(abs(e.amount)), 0)
           from Expense e
           where e.property.user.id = :userId
             and e.date >= :from and e.date <= :to
           group by e.category
           """)
    List<Object[]> sumAmountByCategoryInRange(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
