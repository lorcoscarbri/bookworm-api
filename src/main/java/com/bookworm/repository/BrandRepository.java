package com.bookworm.repository;

import com.bookworm.domain.Brand;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface BrandRepository extends JpaRepository<Brand, UUID> {

    List<Brand> findAllByOrderByNameAsc();

    @Query("select distinct b from Product p join p.brand b join p.categories c "
            + "where c.id = :categoryId order by b.name")
    List<Brand> findByCategory(UUID categoryId);
}
