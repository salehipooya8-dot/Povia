import express from "express";
import cors from "cors";

const app = express();
app.use(cors());
app.use(express.json({ limit: "1mb" }));

const PORT = process.env.PORT || 3000;
const OPENAI_API_KEY = process.env.OPENAI_API_KEY;
const OPENAI_MODEL = process.env.OPENAI_MODEL || "gpt-4.1-mini";

app.get("/health", (_req, res) => res.json({ ok: true, service: "POVIA" }));

app.post("/chat", async (req, res) => {
  try {
    if (!OPENAI_API_KEY) return res.status(503).json({ error: "OPENAI_API_KEY is not configured" });
    const messages = Array.isArray(req.body?.messages) ? req.body.messages : [];
    if (!messages.length) return res.status(400).json({ error: "messages is required" });

    const response = await fetch("https://api.openai.com/v1/responses", {
      method: "POST",
      headers: {
        "Authorization": `Bearer ${OPENAI_API_KEY}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        model: OPENAI_MODEL,
        input: messages.map(m => ({
          role: ["system", "user", "assistant"].includes(m.role) ? m.role : "user",
          content: String(m.content ?? "").slice(0, 12000)
        }))
      })
    });

    const data = await response.json();
    if (!response.ok) return res.status(response.status).json({ error: data?.error?.message || "AI provider error" });
    const reply = (data.output || [])
      .flatMap(item => item.content || [])
      .filter(part => part.type === "output_text")
      .map(part => part.text)
      .join("\n").trim();
    return res.json({ reply: reply || "پاسخی دریافت نشد." });
  } catch (error) {
    return res.status(500).json({ error: error.message || "Internal server error" });
  }
});

app.listen(PORT, "0.0.0.0", () => console.log(`POVIA backend listening on ${PORT}`));
