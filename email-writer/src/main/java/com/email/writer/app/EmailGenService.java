package com.email.writer.app;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class EmailGenService {

	private final WebClient webClient;

	private static final String SYSTEM_PROMPT = """
			You are an expert email writing assistant.

			Your task is to generate professional, natural-sounding email replies.

			Rules:
			- Reply only with the email body.
			- Do NOT generate a subject line.
			- Do NOT wrap the reply in markdown.
			- Preserve the context of the original email.
			- Follow the requested tone if provided.
			- Keep the response concise unless the email clearly requires detail.
			""";

	private final String model;
	private final String apiKey;
	private final String apiUrl;

	public EmailGenService(WebClient webClient, @Value("${nebius.model}") String model,
			@Value("${nebius.api.key}") String apiKey, @Value("${nebius.api.url}") String apiUrl) {

		this.model = model;
		this.apiKey = apiKey;
		this.apiUrl = apiUrl;
		this.webClient = webClient;
	}

	public String generateEmailReply(EmailRequest request) {

		String prompt = buildPrompt(request);

		Map<String, Object> requestBody = Map.of("model", model, "input", prompt, "instructions", SYSTEM_PROMPT);

		// TODO:
		// 1. Send request to Nebius API
		String responseString = this.webClient.post().uri(this.apiUrl).header("Content-Type", "application/json")
				.header("Accept", "*/*").header("Authorization", "Bearer " + this.apiKey)
				.bodyValue(requestBody)
				.retrieve()
				.bodyToMono(String.class).block();
		// 2. Parse response
		// 3. Return generated email

		return extractResponseContent(responseString);
	}

	private String extractResponseContent(String responseString) {
		try {
			ObjectMapper mapper = new ObjectMapper();
			JsonNode rootNode = mapper.readTree(responseString);
			
			JsonNode outputNode = rootNode.path("output");
			String responseText = null;
			
			for (JsonNode node : outputNode) {
			    if ("message".equals(node.path("type").asString())) {

			        JsonNode content = node.path("content");

			        for (JsonNode item : content) {
			            if ("output_text".equals(item.path("type").asString())) {
			                responseText = item.path("text").asString();
			                break;
			            }
			        }

			        break;
			    }
			}
			return responseText;
		} catch (Exception e) {
			return "Error: " + e.getMessage();
		}
	}

	private String buildPrompt(EmailRequest request) {

		StringBuilder prompt = new StringBuilder();

		prompt.append("""
				Generate a reply to the email below.

				Requirements:
				- Do not include a subject line.
				- Write only the email body.
				""");

		if (request.getToneString() != null && !request.getToneString().isBlank()) {
			prompt.append("\nTone: ").append(request.getToneString());
		}

		prompt.append("\n\nOriginal Email:\n").append(request.getEmailContentString());

		return prompt.toString();
	}
}