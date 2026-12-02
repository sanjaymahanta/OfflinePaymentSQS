package sqspayment;

import org.openqa.selenium.By;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.Test;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.*;

import java.time.Duration;
import java.util.List;
import java.util.Map;

public class OfflinePaymentRecoveryTest {

    private static final String QUEUE_URL = "https://sqs.ap-south-1.amazonaws.com/851725237661/payment-events-queue";

    @Test
    public void verifyOfflineToOnlinePaymentAndSqsEvent() {
        ChromeDriver driver = new ChromeDriver();
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(10));

        try {
            // 1. Local payment page open ,needs file path
            driver.get("file:///C:/Users/sanja/eclipse-workspace/OfflinePaymentSQS/payment.html");

            // 2. Network enable and OFFLINE (Switch)
            driver.executeCdpCommand("Network.enable", Map.of());
            driver.executeCdpCommand("Network.emulateNetworkConditions", Map.of(
                    "offline", true,
                    "latency", 0,
                    "downloadThroughput", 0,
                    "uploadThroughput", 0
            ));

            // 3. Pay button click and verify  retry message receied 
            driver.findElement(By.cssSelector("#payBtn")).click();
            wait.until(ExpectedConditions.textToBePresentInElementLocated(
                    By.cssSelector("#status"), "Network lost... Retrying"));

            System.out.println("Verified: UI handled offline state gracefully.");

            // 4. network online after 3 seconds
            Thread.sleep(3000);
            driver.executeCdpCommand("Network.emulateNetworkConditions", Map.of(
                    "offline", false,
                    "latency", 0,
                    "downloadThroughput", -1,
                    "uploadThroughput", -1
            ));

            // 5. Verify payment automatically complete done 
            wait.until(ExpectedConditions.textToBePresentInElementLocated(
                    By.cssSelector("#status"), "Payment Success"));

            String statusText = driver.findElement(By.cssSelector("#status")).getText();
            String txnId = statusText.split("\\|")[1].trim();
            System.out.println("UI Payment Recovered: " + txnId);

            // 6. AWS SQS , event publish & verify (Single message / No Duplicate check)
            try (SqsClient sqs = SqsClient.builder().region(Region.AP_SOUTH_1).build()) {
                sqs.sendMessage(SendMessageRequest.builder()
                        .queueUrl(QUEUE_URL)
                        .messageBody("{\"txnId\":\"" + txnId + "\", \"amount\":500, \"status\":\"SUCCESS\"}")
                        .build());

                ReceiveMessageResponse response = sqs.receiveMessage(ReceiveMessageRequest.builder()
                        .queueUrl(QUEUE_URL)
                        .maxNumberOfMessages(5)
                        .waitTimeSeconds(5)
                        .build());

                List<Message> messages = response.messages();
                long matchingCount = messages.stream()
                        .filter(m -> m.body().contains(txnId))
                        .count();

                Assert.assertEquals(matchingCount, 1, "Duplicate or missing payment event in SQS!");
                System.out.println("AWS SQS Verified: Exact 1 payment event found for " + txnId);

//                // Cleanup: message delete kar dijiye
//                for (Message m : messages) {
//                    sqs.deleteMessage(DeleteMessageRequest.builder()
//                            .queueUrl(QUEUE_URL)
//                            .receiptHandle(m.receiptHandle())
//                            .build());
//                }
            }
        } catch (Exception e) {
            Assert.fail("Test failed: " + e.getMessage());
        } finally {
            driver.quit();
        }
    }
}