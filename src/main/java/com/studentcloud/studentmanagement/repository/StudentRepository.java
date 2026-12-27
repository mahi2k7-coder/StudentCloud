package com.studentcloud.studentmanagement.repository;

import com.studentcloud.studentmanagement.entity.Student;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StudentRepository extends JpaRepository<Student, Long> {

    // Check whether an email already exists
    boolean existsByEmailIgnoreCase(String email);

}
