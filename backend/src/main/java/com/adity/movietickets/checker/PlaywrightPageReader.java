package com.adity.movietickets.checker;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.WaitUntilState;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PlaywrightPageReader {

    private final boolean headless;
    private final double timeoutMs;

    public PlaywrightPageReader(
            @Value("${app.playwright.headless:true}") boolean headless,
            @Value("${app.playwright.timeout-ms:15000}") double timeoutMs
    ) {
        this.headless = headless;
        this.timeoutMs = timeoutMs;
    }

    public PageSnapshot read(String url) {
        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(headless))) {
            Page page = browser.newPage();
            page.setDefaultTimeout(timeoutMs);
            page.navigate(url, new Page.NavigateOptions()
                    .setWaitUntil(WaitUntilState.DOMCONTENTLOADED)
                    .setTimeout(timeoutMs));

            String text = page.locator("body").innerText(new Locator.InnerTextOptions().setTimeout(timeoutMs));
            return new PageSnapshot(page.url(), text);
        }
    }
}
