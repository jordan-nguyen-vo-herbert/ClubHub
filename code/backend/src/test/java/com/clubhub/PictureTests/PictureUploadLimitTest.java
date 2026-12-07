package com.clubhub.PictureTests;

import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.StudentRepository;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A picture over spring.servlet.multipart.max-file-size (5 MB) is refused before PictureController runs.
 * MockMvc doesn't apply that limit, so these tests start ClubHub on a real port, sign in through the sign-in form
 * and upload a 6 MB file, the way a browser would. PictureUploadLimitAdvice should send the user back with the
 * same "up to 2 MB" message as a 3 MB file gets, instead of a bare 413 error.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class PictureUploadLimitTest {
    private static final String PASSWORD = "GoCougs1!";

    private static final int SIX_MB = 6 * 1024 * 1024;

    @LocalServerPort
    private int port;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    // The signed-in session. Kept by hand: java.net.CookieManager doesn't send cookies back to "localhost"
    private String sessionCookie = "";

    @Test
    public void profilePictureOverFiveMegabytesGetsTheTooBigMessage() throws Exception {
        Student student = saveStudent("920000001", "limit.profile@wsu.edu");
        signIn(student);
        String profile = "/students/" + student.getId();

        HttpResponse<String> upload = uploadSixMegabytes("/profile/picture", csrfToken(profile));

        assertThat(upload.statusCode()).isEqualTo(302);
        assertThat(upload.headers().firstValue("Location").orElse("")).endsWith(profile);
        assertThat(get(profile).body()).contains("That picture is too big. Pictures can be up to 2 MB.");
    }

    @Test
    public void clubPictureOverFiveMegabytesGetsTheTooBigMessage() throws Exception {
        Student president = saveStudent("920000002", "limit.club@wsu.edu");
        Club club = new Club("Upload Limit Club", AreaOfInterest.GAMING, "A club for testing upload limits", null, null,
                "limit.club@wsu.edu", president);
        club.addMember(president, ClubRole.PRESIDENT);
        club.approve();
        club = clubRepository.save(club);
        signIn(president);
        String clubPage = "/clubs/" + club.getClubID();

        HttpResponse<String> upload = uploadSixMegabytes(clubPage + "/picture", csrfToken(clubPage));

        assertThat(upload.statusCode()).isEqualTo(302);
        assertThat(upload.headers().firstValue("Location").orElse("")).endsWith(clubPage);
        assertThat(get(clubPage).body()).contains("That picture is too big. Pictures can be up to 2 MB.");
    }

    private Student saveStudent(String studentNumber, String email) {
        return studentRepository.save(new Student(studentNumber, "Lim", "Tester", email, "Computer Science",
                null, null, passwordEncoder.encode(PASSWORD)));
    }

    private void signIn(Student student) throws Exception {
        String form = "email=" + student.getEmail() + "&password=" + PASSWORD + "&_csrf=" + csrfToken("/login");
        HttpResponse<String> response = send(request("/login")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)));
        assertThat(response.headers().firstValue("Location").orElse("")).doesNotContain("error");
    }

    private HttpResponse<String> uploadSixMegabytes(String path, String csrfToken) throws Exception {
        String boundary = "----ClubHubUploadLimitTest";
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"_csrf\"\r\n\r\n" + csrfToken + "\r\n")
                .getBytes(StandardCharsets.UTF_8));
        body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"huge.png\"\r\n"
                + "Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        byte[] picture = new byte[SIX_MB];
        picture[0] = (byte) 0x89;
        picture[1] = 'P';
        picture[2] = 'N';
        picture[3] = 'G';
        body.write(picture);
        body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return send(request(path).header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())));
    }

    private String csrfToken(String path) throws Exception {
        Matcher token = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(get(path).body());
        assertThat(token.find()).as("CSRF token on " + path).isTrue();
        return token.group(1);
    }

    private HttpResponse<String> get(String path) throws Exception {
        return send(request(path));
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        if (!sessionCookie.isEmpty()) {
            request.header("Cookie", sessionCookie);
        }
        HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        response.headers().allValues("Set-Cookie").stream()
                .filter(cookie -> cookie.startsWith("JSESSIONID="))
                .findFirst()
                .ifPresent(cookie -> sessionCookie = cookie.split(";")[0]);
        return response;
    }
}
