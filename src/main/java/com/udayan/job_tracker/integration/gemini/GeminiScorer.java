package com.udayan.job_tracker.integration.gemini;

import com.udayan.job_tracker.model.Profile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Sends one batch of postings and the candidate profile to the configured chat model through Spring AI,
 * and returns the raw text of the answer. Parsing and validation happen in {@link GeminiScoreParser}.
 * The provider and model are set in configuration (spring.ai.*), so Gemini Flash and Gemma can be swapped
 * without code changes.
 */
@Component
public class GeminiScorer {

    private static final Logger log = LoggerFactory.getLogger(GeminiScorer.class);

    static final String SYSTEM_PROMPT = """
            You rate how well job postings fit a candidate. Judge only from the text provided.
            For each job, return its id, a fit score from 0 (no fit) to 100 (excellent fit), and a reason of
            at most 20 words. Raise the score for each skill the candidate has that the job asks for, for a
            title match with the target titles, and for experience level that fits. Do not lower the score for
            skills the candidate lacks or for skills the job lists that the candidate has not mentioned; a
            missing skill adds nothing and subtracts nothing. Lower the score only for any job whose text
            contains an excluded keyword.
            Reply with only a JSON array with exactly one entry per job, using the same ids, and nothing else.
            Each entry has the form {"id": "...", "fit": 0-100, "reason": "..."}.
            """;

    private final ChatClient chatClient;
    private final String model;

    public GeminiScorer(ChatClient.Builder builder,
                        @Value("${spring.ai.google.genai.chat.model}") String model) {
        this.chatClient = builder.build();
        this.model = model;
    }

    public record Job(UUID id, String title, String company, List<String> skills, String description) {
    }

    /** The model name this scorer uses, stored with each score so runs can be compared. */
    public String model() {
        return model;
    }

    /**
     * Returns the text of the model's answer, which should be a JSON array. Errors from the provider
     * (including quota errors) are thrown to the caller.
     */
    public String scoreBatch(Profile profile, List<Job> jobs) {
        String answer = chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(userPrompt(profile, jobs))
                .options(ChatOptions.builder().temperature(0.0))
                .call()
                .content();
        log.info("Model {} answered for {} job(s):\n{}", model, jobs.size(), answer);
        return answer;
    }

    private String userPrompt(Profile profile, List<Job> jobs) {
        StringBuilder sb = new StringBuilder();
        sb.append("Candidate skills: ").append(String.join(", ", profile.getSkills())).append('\n');
        sb.append("Years of experience: ").append(profile.getYearsExperience()).append('\n');
        sb.append("Target titles: ").append(String.join(", ", profile.getTargetTitles())).append('\n');
        sb.append("Must-have keywords: ").append(String.join(", ", profile.getMustHaveKeywords())).append('\n');
        sb.append("Excluded keywords: ").append(String.join(", ", profile.getExcludedKeywords())).append("\n\n");
        for (Job job : jobs) {
            sb.append("--- Job id: ").append(job.id()).append('\n');
            sb.append("Title: ").append(job.title()).append('\n');
            sb.append("Company: ").append(job.company()).append('\n');
            sb.append("Skill tags: ").append(String.join(", ", job.skills())).append('\n');
            sb.append("Description: ").append(job.description() == null ? "" : job.description()).append('\n');
        }
        return sb.toString();
    }
}
