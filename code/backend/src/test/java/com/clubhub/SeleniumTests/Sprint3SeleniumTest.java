package com.clubhub.SeleniumTests;

import com.clubhub.entities.AreaOfInterest;
import com.clubhub.entities.Club;
import com.clubhub.entities.ClubRole;
import com.clubhub.entities.Feedback;
import com.clubhub.entities.FeedbackCategory;
import com.clubhub.entities.Student;
import com.clubhub.repository.ClubRepository;
import com.clubhub.repository.FeedbackRepository;
import com.clubhub.repository.StudentRepository;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Browser tests for the Sprint 3 pages: the feedback form (FR-008.2) and the administrator's review,
 * feedback and role pages (FR-009.2). Unlike the MockMvc tests, these start ClubHub on a real port and click
 * through it in Chrome, so they catch problems only a browser sees, like a form the browser won't submit.
 *
 * They use their own H2 database so they never share data with the MockMvc tests. If Chrome can't start on
 * this machine the tests are skipped, not failed, so the build still works without a browser.
 * Set SELENIUM_HEADLESS=false to watch Chrome run them.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:clubhubselenium;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@ActiveProfiles("test")
@Tag("selenium")
public class Sprint3SeleniumTest {
    private static final String PASSWORD = "GoCougs1!";

    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);

    @LocalServerPort
    private int port;

    @Value("${clubhub.admin.username}")
    private String adminUsername;

    @Value("${clubhub.admin.password}")
    private String adminPassword;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private ClubRepository clubRepository;

    @Autowired
    private FeedbackRepository feedbackRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private WebDriver driver;

    private WebDriverWait wait;

    /**
     * Starts a fresh Chrome for each test, or skips the test when Chrome isn't installed.
     */
    @BeforeEach
    public void startBrowser() {
        ChromeOptions options = new ChromeOptions();
        if (!"false".equalsIgnoreCase(System.getenv("SELENIUM_HEADLESS"))) {
            options.addArguments("--headless=new");
        }
        options.addArguments("--window-size=1280,900", "--no-sandbox", "--disable-dev-shm-usage");
        try {
            driver = new ChromeDriver(options);
        } catch (WebDriverException noChrome) {
            Assumptions.abort("Chrome is not available on this machine: " + noChrome.getMessage());
        }
        wait = new WebDriverWait(driver, Duration.ofSeconds(5));
    }

    /**
     * Closes Chrome so a failed test doesn't leave browsers running.
     */
    @AfterEach
    public void closeBrowser() {
        if (driver != null) {
            driver.quit();
        }
    }

    @Test
    @DisplayName("Student opens Send feedback from the header and sends a suggestion")
    public void studentSendsFeedbackFromTheHeader() {
        Student student = saveStudent("Priya");
        signIn(student.getEmail(), PASSWORD);

        driver.findElement(By.linkText("Send feedback")).click();
        wait.until(ExpectedConditions.titleIs("Send Feedback - ClubHub"));

        new Select(driver.findElement(By.id("category"))).selectByVisibleText("Suggestion");
        driver.findElement(By.id("message")).sendKeys("Please add a filter for meeting day.");
        assertThat(driver.findElement(By.id("message-count")).getText()).isEqualTo("36 / 1000 characters");

        driver.findElement(By.xpath("//button[text()='Send feedback']")).click();

        WebElement confirmation = wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(".success")));
        assertThat(confirmation.getText()).isEqualTo("Thanks, your feedback was received.");
        assertThat(driver.findElement(By.id("message")).getAttribute("value")).isEmpty();
    }

    @Test
    @DisplayName("Empty feedback shows an error under each field")
    public void emptyFeedbackShowsFieldErrors() {
        Student student = saveStudent("Marcus");
        signIn(student.getEmail(), PASSWORD);
        open("/feedback");

        ((JavascriptExecutor) driver).executeScript("document.querySelector('form[action=\"/feedback\"]').noValidate = true;");
        driver.findElement(By.xpath("//button[text()='Send feedback']")).click();

        wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(".error")));
        String page = driver.findElement(By.tagName("section")).getText();
        assertThat(page).contains("Choose a category", "Enter your feedback");
        assertThat(page).doesNotContain("Thanks, your feedback was received.");
    }

    @Test
    @DisplayName("Header shows the administrator's links and hides the student-only ones")
    public void headerFollowsTheRole() {
        Student student = saveStudent("Sofia");
        signIn(student.getEmail(), PASSWORD);
        String studentHeader = driver.findElement(By.cssSelector(".site-header")).getText();
        assertThat(studentHeader).contains("Register a club", "My Club Requests", "Send feedback");
        assertThat(studentHeader).doesNotContain("Review clubs", "Feedback inbox");
        signOut();

        signIn(adminUsername, adminPassword);
        String adminHeader = driver.findElement(By.cssSelector(".site-header")).getText();
        assertThat(adminHeader).contains("Review clubs", "Feedback inbox", "Signed in as Administrator");
        assertThat(adminHeader).doesNotContain("Register a club", "My Club Requests", "Send feedback");
    }

    @Test
    @DisplayName("Administrator approves a pending club and the founder sees it approved")
    public void administratorApprovesAPendingClub() {
        Student founder = saveStudent("Butch");
        Club club = savePendingClub("Selenium Chess " + NEXT_ID.get(), founder);

        signIn(adminUsername, adminPassword);
        driver.findElement(By.linkText("Review clubs")).click();
        wait.until(ExpectedConditions.titleIs("Review Clubs - ClubHub"));

        WebElement card = driver.findElement(By.id("club-" + club.getClubID()));
        assertThat(card.findElement(By.cssSelector(".status-badge")).getText()).isEqualTo("Pending");
        card.findElement(By.xpath(".//button[text()='Approve']")).click();

        assertThat(successMessage()).isEqualTo("Approved " + club.getClubName() + ".");
        assertThat(driver.findElement(By.id("club-" + club.getClubID())).findElement(By.cssSelector(".status-badge")).getText())
                .isEqualTo("Approved");

        driver.findElement(By.linkText("Pending")).click();
        assertThat(driver.findElements(By.id("club-" + club.getClubID()))).isEmpty();

        signOut();
        signIn(founder.getEmail(), PASSWORD);
        driver.findElement(By.linkText("My Club Requests")).click();
        assertThat(driver.findElement(By.cssSelector(".request-list")).getText()).contains(club.getClubName(), "Approved");
    }

    @Test
    @DisplayName("Rejecting needs a reason, and the founder sees the reason on My Club Requests")
    public void rejectingNeedsAReasonAndTheFounderSeesIt() {
        Student founder = saveStudent("Ana");
        Club club = savePendingClub("Selenium Hiking " + NEXT_ID.get(), founder);
        String reason = "A hiking club is already registered.";

        signIn(adminUsername, adminPassword);
        open("/admin/clubs");
        driver.findElement(By.id("club-" + club.getClubID()))
            .findElement(By.xpath(".//button[text()='Reject']")).click();

        By errorLocator = By.cssSelector(
            "#club-" + club.getClubID() + " .error"
        );

        String errorMessage = wait.until(
            ExpectedConditions.visibilityOfElementLocated(errorLocator)
        ).getText();

        assertThat(errorMessage)
            .isEqualTo("Enter a reason for rejecting this club.");

        WebElement updatedCard = wait.until(
            ExpectedConditions.visibilityOfElementLocated(
                By.id("club-" + club.getClubID())
            )
        );

        assertThat(updatedCard.findElement(By.cssSelector(".status-badge")).getText())
            .isEqualTo("Pending");

        updatedCard.findElement(By.name("reason")).sendKeys(reason);

        updatedCard.findElement(By.xpath(".//button[text()='Reject']")).click();

        assertThat(successMessage()).isEqualTo("Rejected " + club.getClubName() + ".");
        assertThat(driver.findElement(By.id("club-" + club.getClubID())).getText()).contains("Reason: " + reason);

        signOut();
        signIn(founder.getEmail(), PASSWORD);
        open("/clubs/mine");
        String requests = driver.findElement(By.cssSelector(".request-list")).getText();
        assertThat(requests).contains(club.getClubName(), "Rejected", "Reason: " + reason);
    }

    @Test
    @DisplayName("Administrator deletes a club after confirming")
    public void administratorDeletesAClub() {
        Student founder = saveStudent("Lee");
        Club club = savePendingClub("Selenium Delete " + NEXT_ID.get(), founder);

        signIn(adminUsername, adminPassword);
        open("/admin/clubs");
        driver.findElement(By.id("club-" + club.getClubID())).findElement(By.xpath(".//button[text()='Delete']")).click();
        wait.until(ExpectedConditions.alertIsPresent()).accept();

        assertThat(successMessage()).isEqualTo("Deleted " + club.getClubName() + ".");
        assertThat(driver.findElements(By.id("club-" + club.getClubID()))).isEmpty();
    }

    @Test
    @DisplayName("Administrator reads feedback in the inbox with the sender's name and email")
    public void administratorReadsFeedback() {
        Student sender = saveStudent("Jordan");
        String message = "The club search could use a meeting-day filter " + NEXT_ID.get();
        feedbackRepository.save(new Feedback(FeedbackCategory.SUGGESTION, message, sender));

        signIn(adminUsername, adminPassword);
        driver.findElement(By.linkText("Feedback inbox")).click();
        wait.until(ExpectedConditions.titleIs("Feedback - ClubHub"));

        String inbox = driver.findElement(By.tagName("section")).getText();
        assertThat(inbox).contains(message, "Suggestion", sender.getFirstName() + " " + sender.getLastName(), sender.getEmail());
    }

    @Test
    @DisplayName("Administrator changes a member's role on the member page")
    public void administratorChangesAMembersRole() {
        Student founder = saveStudent("Tirth");
        Student member = saveStudent("Yohann");
        Club club = new Club("Selenium Robotics " + NEXT_ID.get(), AreaOfInterest.ENGINEERING_ARCHITECTURE,
                "A club for testing roles", founder);
        club.addMember(founder, ClubRole.PRESIDENT);
        club.addMember(member, ClubRole.REGULARMEMBER);
        club.approve();
        club = clubRepository.save(club);

        signIn(adminUsername, adminPassword);
        open("/clubs/" + club.getClubID() + "/members");

        WebElement row = driver.findElement(By.xpath("//li[contains(@class,'request')][.//a[text()='"
                + member.getFirstName() + " " + member.getLastName() + "']]"));
        new Select(row.findElement(By.name("role"))).selectByVisibleText("Treasurer");
        row.findElement(By.xpath(".//button[text()='Save role']")).click();

        assertThat(successMessage()).isEqualTo(member.getFirstName() + " " + member.getLastName() + " is now Treasurer.");
    }

    /**
     * Saves a student with a hashed password, the way the profile form does, so they can sign in.
     * Each student gets their own WSU ID and email so tests never collide.
     *
     * @param firstName the student's first name
     * @return the saved student
     */
    private Student saveStudent(String firstName) {
        int id = NEXT_ID.getAndIncrement();
        String studentNumber = String.format("0%08d", 70000000 + id);
        String email = firstName.toLowerCase() + ".selenium" + id + "@wsu.edu";
        return studentRepository.save(new Student(studentNumber, firstName, "Tester", email, "Computer Science",
                null, null, passwordEncoder.encode(PASSWORD)));
    }

    /**
     * Saves a pending club the way ClubController does: the founder is its President.
     *
     * @param name    the club's name
     * @param founder the student who registered it
     * @return the saved club
     */
    private Club savePendingClub(String name, Student founder) {
        Club club = new Club(name, AreaOfInterest.GAMING, "A club registered by the Selenium tests", null, null,
                "club.contact@wsu.edu", founder);
        club.addMember(founder, ClubRole.PRESIDENT);
        return clubRepository.save(club);
    }

    /**
     * Opens a ClubHub page on the port this test's server started on.
     *
     * @param path the page, such as /admin/clubs
     */
    private void open(String path) {
        driver.get("http://localhost:" + port + path);
    }

    /**
     * Signs in through the real sign-in page and waits until ClubHub sends the browser on.
     *
     * @param username a student's email, or the administrator's username
     * @param password the password for that account
     */
    private void signIn(String username, String password) {
        open("/login");
        driver.findElement(By.id("email")).sendKeys(username);
        driver.findElement(By.id("password")).sendKeys(password);
        driver.findElement(By.xpath("//button[text()='Sign in']")).click();
        wait.until(ExpectedConditions.not(ExpectedConditions.urlContains("/login")));
    }

    /**
     * Signs out with the header button and waits for the signed-out header.
     */
    private void signOut() {
        driver.findElement(By.xpath("//header//button[text()='Sign out']")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.linkText("Sign in")));
    }

    /**
     * Waits for the green message an action shows and returns its text.
     *
     * @return the success message
     */
    private String successMessage() {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(".success"))).getText();
    }
}
