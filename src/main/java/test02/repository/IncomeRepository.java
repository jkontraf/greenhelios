package test02.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import test02.model.Income;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface IncomeRepository extends JpaRepository<Income, Long> {

    @EntityGraph(attributePaths = "property")
    List<Income> findTop50ByPropertyUserIdOrderByDateDescIdDesc(Long userId);

    @EntityGraph(attributePaths = {"property", "property.user"})
    @Query("""
           select i from Income i
           where i.property.user.id = :userId
             and i.date >= :from and i.date <= :to
           order by i.date asc, i.id asc
           """)
    List<Income> findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(
            @Param("userId") Long userId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    @Query("""
           select coalesce(sum(i.amount), 0)
           from Income i
           where i.property.user.id = :userId
             and i.date >= :from and i.date <= :to
           """)
    BigDecimal sumAmountInRange(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
