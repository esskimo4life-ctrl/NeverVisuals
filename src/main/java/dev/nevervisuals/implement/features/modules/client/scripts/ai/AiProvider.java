package dev.nevervisuals.implement.features.modules.client.scripts.ai;

import java.util.List;

/**
 * Supported AI providers for the in-game Scripts Chat.
 * Every provider uses the player's own account or API key (zero developer cost).
 */
public enum AiProvider {
   OPENROUTER(
      "OpenRouter",
      "https://openrouter.ai/api/v1/chat/completions",
      "https://openrouter.ai/keys",
      true,
      false,
      List.of(
         new ModelOpt("deepseek/deepseek-chat-v3-0324:free", "DeepSeek V3 (Free)"),
         new ModelOpt("deepseek/deepseek-r1:free", "DeepSeek R1 (Free)"),
         new ModelOpt("qwen/qwen-2.5-coder-32b-instruct:free", "Qwen Coder 32B (Free)"),
         new ModelOpt("deepseek/deepseek-chat", "DeepSeek V3"),
         new ModelOpt("anthropic/claude-sonnet-4", "Claude Sonnet 4"),
         new ModelOpt("openai/gpt-4.1-mini", "ChatGPT 4.1 Mini"),
         new ModelOpt("google/gemini-2.5-flash", "Gemini 2.5 Flash")
      )
   ),
   DEEPSEEK(
      "DeepSeek",
      "https://api.deepseek.com/chat/completions",
      "https://platform.deepseek.com/api_keys",
      false,
      false,
      List.of(
         new ModelOpt("deepseek-chat", "DeepSeek V3"),
         new ModelOpt("deepseek-reasoner", "DeepSeek R1")
      )
   ),
   GEMINI(
      "Gemini",
      "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
      "https://aistudio.google.com/apikey",
      false,
      false,
      List.of(
         new ModelOpt("gemini-2.5-flash", "Gemini 2.5 Flash"),
         new ModelOpt("gemini-2.5-pro", "Gemini 2.5 Pro")
      )
   ),
   OPENAI(
      "ChatGPT",
      "https://api.openai.com/v1/chat/completions",
      "https://platform.openai.com/api-keys",
      false,
      false,
      List.of(
         new ModelOpt("gpt-4.1-mini", "GPT-4.1 Mini"),
         new ModelOpt("gpt-4.1", "GPT-4.1"),
         new ModelOpt("gpt-4o-mini", "GPT-4o Mini")
      )
   ),
   CLAUDE(
      "Claude",
      "https://api.anthropic.com/v1/messages",
      "https://console.anthropic.com/settings/keys",
      false,
      true,
      List.of(
         new ModelOpt("claude-sonnet-4-20250514", "Claude Sonnet 4"),
         new ModelOpt("claude-3-5-haiku-20241022", "Claude 3.5 Haiku")
      )
   ),
   GROQ(
      "Groq",
      "https://api.groq.com/openai/v1/chat/completions",
      "https://console.groq.com/keys",
      false,
      false,
      List.of(
         new ModelOpt("llama-3.3-70b-versatile", "Llama 3.3 70B (Free)"),
         new ModelOpt("deepseek-r1-distill-llama-70b", "DeepSeek R1 70B (Free)"),
         new ModelOpt("qwen-qwq-32b", "Qwen QwQ 32B (Free)")
      )
   ),
   LOCAL(
      "Локальный",
      "http://127.0.0.1:1234/v1/chat/completions",
      "http://127.0.0.1:1234",
      false,
      false,
      List.of(
         new ModelOpt("local-model", "LM Studio / Ollama")
      )
   );

   public record ModelOpt(String id, String label) {}

   public final String label;
   public final String defaultEndpoint;
   public final String keyUrl;
   public final boolean supportsOAuth;
   public final boolean anthropicFormat;
   public final List<ModelOpt> models;

   AiProvider(String label, String defaultEndpoint, String keyUrl, boolean supportsOAuth, boolean anthropicFormat, List<ModelOpt> models) {
      this.label = label;
      this.defaultEndpoint = defaultEndpoint;
      this.keyUrl = keyUrl;
      this.supportsOAuth = supportsOAuth;
      this.anthropicFormat = anthropicFormat;
      this.models = models;
   }

   public ModelOpt defaultModel() {
      return this.models.get(0);
   }

   public ModelOpt findModel(String id) {
      if (id != null) {
         for (ModelOpt m : this.models) {
            if (m.id.equals(id)) return m;
         }
      }
      return defaultModel();
   }
}
