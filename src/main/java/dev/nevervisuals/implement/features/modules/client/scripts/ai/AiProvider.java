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
         new ModelOpt("openrouter/free", "Auto Free (Best)"),
         new ModelOpt("qwen/qwen3-coder:free", "Qwen3 Coder (Free)"),
         new ModelOpt("deepseek/deepseek-r1-0528:free", "DeepSeek R1 (Free)"),
         new ModelOpt("deepseek/deepseek-chat", "DeepSeek V3"),
         new ModelOpt("anthropic/claude-sonnet-4.6", "Claude Sonnet 4.6"),
         new ModelOpt("openai/gpt-5-mini", "GPT-5 Mini"),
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
         new ModelOpt("deepseek-reasoner", "DeepSeek Reasoner")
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
         new ModelOpt("gemini-2.5-pro", "Gemini 2.5 Pro"),
         new ModelOpt("gemini-2.5-flash-lite", "Gemini 2.5 Flash-Lite")
      )
   ),
   OPENAI(
      "ChatGPT",
      "https://api.openai.com/v1/chat/completions",
      "https://platform.openai.com/api-keys",
      false,
      false,
      List.of(
         new ModelOpt("gpt-5-mini", "GPT-5 Mini"),
         new ModelOpt("gpt-5", "GPT-5"),
         new ModelOpt("gpt-4.1-mini", "GPT-4.1 Mini")
      )
   ),
   CLAUDE(
      "Claude",
      "https://api.anthropic.com/v1/messages",
      "https://console.anthropic.com/settings/keys",
      false,
      true,
      List.of(
         new ModelOpt("claude-sonnet-4-6", "Claude Sonnet 4.6"),
         new ModelOpt("claude-haiku-4-5-20251001", "Claude Haiku 4.5")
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
         new ModelOpt("qwen/qwen3-32b", "Qwen3 32B (Free)"),
         new ModelOpt("meta-llama/llama-4-scout-17b-16e-instruct", "Llama 4 Scout (Free)"),
         new ModelOpt("openai/gpt-oss-120b", "GPT-OSS 120B (Free)")
      )
   ),
   LOCAL(
      "Локальный",
      "http://127.0.0.1:11434/v1/chat/completions",
      "http://127.0.0.1:11434",
      false,
      false,
      List.of(
         new ModelOpt("local-model", "Авто / Локальная")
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
