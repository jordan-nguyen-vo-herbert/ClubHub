package com.clubhub.SeleniumTests;
import java.time.Duration;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class Tests {
    public static void main(String[] args) {
        // Selenium 4.14.1 doesn't know this Chrome's DevTools version. The test doesn't use DevTools, so hide the warnings
        Logger.getLogger("org.openqa.selenium").setLevel(Level.SEVERE);
        WebDriver driver = new ChromeDriver();

        driver.get("https://clubhub-production-07456829.up.railway.app/");
        System.out.println("Opening up page...");
        System.out.println("Title: " + driver.getTitle());

        // Testing profile 
        StudentTest jordan = new StudentTest("11983460", "Jordan", "Nguyen-Vo Herbert", "j.nguyen-voherbert@wsu.edu", "Computer Science", "123456");
        createProfile(driver, jordan);
        assertProfileCreation(driver, jordan);

        // signOut(driver);
        // System.out.println("Sign-out completed successfully.");
        
        // homePage(driver);

        // signIn(driver, jordan);
        // System.out.println("Sign-in completed successfully.");
        // System.out.println("All web tests completed successfully");

        driver.quit(); // closes Chrome and ends the program
    }

    public static void createProfile(WebDriver driver, StudentTest student) {
        // Click Create Student profile
        System.out.println("Creating a Student Profile: ");
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(5));

        wait.until(ExpectedConditions.elementToBeClickable(By.linkText("Create a student profile"))).click();

        driver.findElement(By.id("studentNumber")).sendKeys(student.getStudentNumber());
        driver.findElement(By.id("firstName")).sendKeys(student.getFirstName());
        driver.findElement(By.id("lastName")).sendKeys(student.getLastName());
        driver.findElement(By.id("email")).sendKeys((student.getEmail()));
        driver.findElement(By.id("major")).sendKeys(student.getMajor());

        driver.findElement(By.id("password")).sendKeys(student.getPassword());
        

        // To select from Options
        Select gender = new Select(driver.findElement(By.id("gender")));
        gender.selectByVisibleText("Man");

        Select pronouns = new Select(driver.findElement(By.id("pronouns")));
        pronouns.selectByVisibleText("he/him");

        driver.findElement(By.xpath("//button[text()='Create profile']")).click();
    }

    public static void homePage(WebDriver driver) {
        driver.findElement(By.linkText("Home")).click();
    }

    public static void signOut(WebDriver driver) {
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(5));

        driver.findElement(By.xpath("//button[text()='Sign out']")).click();
        // Signed out once the header shows the Sign in link again
        wait.until(ExpectedConditions.elementToBeClickable(By.linkText("Sign in")));
    }

    public static void signIn(WebDriver driver, StudentTest student) {
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(5));

        wait.until(ExpectedConditions.elementToBeClickable(By.linkText("Sign in"))).click();

        // Fill the form once the sign-in page has loaded
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("email"))).sendKeys(student.getEmail());
        driver.findElement(By.id("password")).sendKeys(student.getPassword());
        // Click sign in button
        driver.findElement(By.xpath("//button[text()='Sign in']")).click();
        wait.until(ExpectedConditions.elementToBeClickable(By.xpath("//button[text()='Sign out']")));
    }

    /* 
        Upon creation of a profile, the user is brought to their profile that is populated with the information from 
        "Create a student profile" form. This test verifies that the information is displayed accurately. 
    */
    public static void assertProfileCreation(WebDriver driver, StudentTest student) {
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(5));
        wait.until(ExpectedConditions.urlContains("/students/"));

        assertEquals("Wrong Name", driver.findElement(By.tagName("h1")).getText(), "Name");
        assertEquals(student.getStudentNumber(), driver.findElement(By.xpath("//li[contains(., 'WSU ID:')]/span")).getText(), "WSU ID");
        assertEquals(student.getEmail(), driver.findElement(By.xpath("//li[contains(., 'Email:')]/span")).getText(), "Email");
        assertEquals(student.getMajor(), driver.findElement(By.xpath("//li[contains(., 'Major:')]/span")).getText(), "Major");
        System.out.println("Profile creation completed successfully.");
    }
}