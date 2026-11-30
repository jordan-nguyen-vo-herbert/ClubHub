package com.clubhub.security;

import java.util.Locale;

import com.clubhub.entities.Student;
import com.clubhub.repository.AdministratorRepository;
import com.clubhub.repository.StudentRepository;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service // Spring Security finds this bean and uses it to look users up when someone signs in
public class AccountUserDetailsService implements UserDetailsService {
    private final AdministratorRepository administratorRepository;
    private final StudentRepository studentRepository;

    public AccountUserDetailsService(AdministratorRepository administratorRepository, StudentRepository studentRepository) { // Spring passes both in automatically
        this.administratorRepository = administratorRepository;
        this.studentRepository = studentRepository;
    }

    // Called with whatever was typed in the "email" field of the sign-in form
    // The administrator's username (e.g. "admin") first, otherwise a student's WSU email (FR-009-02, FR-010-01).
    // They can't clash: a student's email always contains "@wsu.edu", the administrator's username doesn't
    @Override
    public UserDetails loadUserByUsername(String typed) throws UsernameNotFoundException {
        String username = typed == null ? "" : typed.trim().toLowerCase(Locale.ROOT);
        return administratorRepository.findByUsername(username)
                .<UserDetails>map(AdminPrincipal::new)
                // No match -> UsernameNotFoundException, which Spring reports the same way as a wrong password,
                // so the sign-in page never reveals which emails have a profile (NFR-010-02)
                .orElseGet(() -> studentRepository.findByEmail(Student.normalizeEmail(typed))
                        .map(StudentPrincipal::new)
                        .orElseThrow(() -> new UsernameNotFoundException("No account for this email")));
    }
}
