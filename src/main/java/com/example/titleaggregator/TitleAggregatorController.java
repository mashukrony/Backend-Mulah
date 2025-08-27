package com.example.titleaggregator;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.ui.Model;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import java.util.Comparator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@SpringBootApplication
public class TitleAggregatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(TitleAggregatorApplication.class, args);
    }
}

@Controller
class TitleAggregatorController {

    @GetMapping("/")
    public String getTitles(Model model) {
        List<Article> articles = new ArrayList<>();
        LocalDate startDate = LocalDate.of(2022, 1, 1);
        LocalDate currentDate = LocalDate.now();
        
        // Scrape articles from multiple dates (from today backwards to startDate)
        LocalDate dateToScrape = currentDate;
        int maxDaysToScrape = 30; // Limit to prevent too many requests
        
        for (int i = 0; i < maxDaysToScrape && !dateToScrape.isBefore(startDate); i++) {
            try {
                String url = formatArchiveUrl(dateToScrape);
                System.out.println("Scraping: " + url);
                
                Document doc = Jsoup.connect(url)
                        .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                        .timeout(10000)
                        .get();
                
                // Updated selector based on The Verge's current structure
                Elements titleElements = doc.select("h2 a, h3 a, .c-entry-box--compact__title a");
                
                for (Element element : titleElements) {
                    String title = element.text();
                    String articleUrl = element.attr("abs:href");
                    
                    // Extract date from URL if possible
                    LocalDate articleDate = extractDateFromUrl(articleUrl);
                    if (articleDate == null) {
                        articleDate = dateToScrape; // Fallback to archive date
                    }
                    
                    if (!articleDate.isBefore(startDate)) {
                        articles.add(new Article(title, articleUrl, articleDate));
                    }
                }
                
                // Add delay to be respectful to the server
                Thread.sleep(1000);
                
            } catch (IOException | InterruptedException e) {
                e.printStackTrace();
                // Continue with next date if error occurs
            }
            
            // Move to previous day
            dateToScrape = dateToScrape.minusDays(1);
        }
        
        // Sort articles anti-chronologically
        Collections.sort(articles, Comparator.comparing(Article::getDate).reversed());
        
        model.addAttribute("articles", articles);
        return "index";
    }
    
    private String formatArchiveUrl(LocalDate date) {
        return String.format("https://www.theverge.com/archives/%d/%d/%d", 
                            date.getYear(), date.getMonthValue(), date.getDayOfMonth());
    }
    
    private LocalDate extractDateFromUrl(String url) {
        // Pattern to extract date from The Verge URLs like:
        // https://www.theverge.com/2023/5/11/23718202/whales-deaths-offshore-wind-farms-misinformation
        Pattern pattern = Pattern.compile("https://www.theverge.com/(\\d{4})/(\\d{1,2})/(\\d{1,2})/");
        Matcher matcher = pattern.matcher(url);
        
        if (matcher.find()) {
            try {
                int year = Integer.parseInt(matcher.group(1));
                int month = Integer.parseInt(matcher.group(2));
                int day = Integer.parseInt(matcher.group(3));
                return LocalDate.of(year, month, day);
            } catch (Exception e) {
                System.err.println("Error parsing date from URL: " + url);
            }
        }
        
        return null;
    }
}

class Article {
    private String title;
    private String url;
    private LocalDate date;
    
    public Article(String title, String url, LocalDate date) {
        this.title = title;
        this.url = url;
        this.date = date;
    }
    
    // Getters
    public String getTitle() { return title; }
    public String getUrl() { return url; }
    public LocalDate getDate() { return date; }
}