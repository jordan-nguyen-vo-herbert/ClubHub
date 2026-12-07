package com.clubhub.PictureTests;

import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.StudentRepository;
import com.clubhub.security.StudentPrincipal;
import com.clubhub.support.WithMockAdmin;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Profile pictures and club icons: uploading, showing them in place of the letters, removing them, and who's allowed.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("test")
public class PictureUploadTest {

    /** The first bytes of a real PNG file followed by padding, enough to pass the file-type check. */
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Test
    public void studentUploadsAProfilePictureThatReplacesTheirInitials() throws Exception {
        Student student = saveStudent("930000001", "Pat", "pic.student@wsu.edu");

        mockMvc.perform(multipart("/profile/picture").file(png()).with(as(student)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("pictureSuccess", "Profile picture updated."));

        mockMvc.perform(get("/pictures/students/" + student.getId()).with(as(student)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG));
        String profile = page("/students/" + student.getId(), student);
        assertThat(profile).contains("src=\"/pictures/students/" + student.getId() + "?v=", "Remove picture");
    }

    @Test
    public void studentWithoutAPictureStillShowsInitials() throws Exception {
        Student student = saveStudent("930000002", "Pat", "pic.none@wsu.edu");

        String profile = page("/students/" + student.getId(), student);

        assertThat(profile).contains(">PT<", "Upload").doesNotContain("/pictures/students/", "Remove picture");
        mockMvc.perform(get("/pictures/students/" + student.getId()).with(as(student))).andExpect(status().isNotFound());
    }

    @Test
    public void uploadFormOnlyShowsOnYourOwnProfile() throws Exception {
        Student owner = saveStudent("930000003", "Pat", "pic.owner@wsu.edu");
        Student visitor = saveStudent("930000004", "Mia", "pic.visitor@wsu.edu");

        assertThat(page("/students/" + owner.getId(), visitor)).doesNotContain("Profile picture", "/profile/picture");
    }

    @Test
    public void nonImagesAndTooBigFilesAreRefused() throws Exception {
        Student student = saveStudent("930000005", "Pat", "pic.bad@wsu.edu");
        MockMultipartFile text = new MockMultipartFile("file", "notes.png", "image/png", "just some text".getBytes());
        MockMultipartFile svg = new MockMultipartFile("file", "logo.svg", "image/svg+xml", "<svg></svg>".getBytes());
        byte[] huge = new byte[3 * 1024 * 1024];
        System.arraycopy(PNG, 0, huge, 0, PNG.length);
        MockMultipartFile big = new MockMultipartFile("file", "big.png", "image/png", huge);

        mockMvc.perform(multipart("/profile/picture").file(text).with(as(student)).with(csrf()))
                .andExpect(flash().attribute("pictureError", "Pictures must be PNG, JPG, GIF or WebP."));
        mockMvc.perform(multipart("/profile/picture").file(svg).with(as(student)).with(csrf()))
                .andExpect(flash().attribute("pictureError", "Pictures must be PNG, JPG, GIF or WebP."));
        mockMvc.perform(multipart("/profile/picture").file(big).with(as(student)).with(csrf()))
                .andExpect(flash().attribute("pictureError", "That picture is too big. Pictures can be up to 2 MB."));
        mockMvc.perform(get("/pictures/students/" + student.getId()).with(as(student))).andExpect(status().isNotFound());
    }

    @Test
    public void removingAProfilePictureBringsBackTheInitials() throws Exception {
        Student student = saveStudent("930000006", "Pat", "pic.remove@wsu.edu");
        mockMvc.perform(multipart("/profile/picture").file(png()).with(as(student)).with(csrf()));

        mockMvc.perform(post("/profile/picture/remove").with(as(student)).with(csrf()))
                .andExpect(flash().attribute("pictureSuccess", "Profile picture removed."));

        mockMvc.perform(get("/pictures/students/" + student.getId()).with(as(student))).andExpect(status().isNotFound());
    }

    @Test
    public void officerUploadsAClubPictureThatShowsOnTheClubAndSearchPages() throws Exception {
        Student president = saveStudent("930000007", "Pat", "pic.president@wsu.edu");
        Club club = saveClub(president);

        mockMvc.perform(multipart("/clubs/" + club.getClubID() + "/picture").file(png()).with(as(president)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("pictureSuccess", "Club picture updated."));

        String picture = "src=\"/pictures/clubs/" + club.getClubID() + "?v=";
        assertThat(page("/clubs/" + club.getClubID(), president)).contains(picture, "Club picture");
        assertThat(page("/clubs/search/filter?keyword=Picture", president)).contains(picture);
    }

    @Test
    public void regularMemberCannotChangeTheClubPicture() throws Exception {
        Student president = saveStudent("930000008", "Pat", "pic.top@wsu.edu");
        Student member = saveStudent("930000009", "Mia", "pic.member@wsu.edu");
        Club club = saveClub(president);
        club.addMember(member, ClubRole.REGULARMEMBER);
        clubRepository.save(club);

        assertThat(page("/clubs/" + club.getClubID(), member)).doesNotContain("Club picture");
        mockMvc.perform(multipart("/clubs/" + club.getClubID() + "/picture").file(png()).with(as(member)).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockAdmin
    public void administratorHasNoProfilePictureToUpload() throws Exception {
        mockMvc.perform(multipart("/profile/picture").file(png()).with(csrf())).andExpect(status().isForbidden());
    }

    private MockMultipartFile png() {
        return new MockMultipartFile("file", "photo.png", "image/png", PNG);
    }

    private String page(String url, Student student) throws Exception {
        return mockMvc.perform(get(url).with(as(student)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private RequestPostProcessor as(Student student) {
        return user(new StudentPrincipal(student));
    }

    private Student saveStudent(String studentNumber, String firstName, String email) {
        return studentRepository.save(new Student(studentNumber, firstName, "Tester", email, "Computer Science",
                null, null, "not-a-real-hash"));
    }

    private Club saveClub(Student president) {
        Club club = new Club("Picture Test Club", AreaOfInterest.GAMING, "A club for testing pictures", null, null,
                "pictures.test@wsu.edu", president);
        club.addMember(president, ClubRole.PRESIDENT);
        club.approve();
        return clubRepository.save(club);
    }
}
