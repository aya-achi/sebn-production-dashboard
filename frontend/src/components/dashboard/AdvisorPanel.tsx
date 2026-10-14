import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Card } from "@/components/ui/card";
import { Send, Sparkles, AlertCircle } from "lucide-react";
import { askAdvisor, type AdvisorResponse } from "@/services/advisorService";
import { cn } from "@/lib/utils";

interface Message {
  type: "user" | "advisor";
  content: string;
  references?: string[];
}

export function AdvisorPanel() {
  const [question, setQuestion] = useState("");
  const [messages, setMessages] = useState<Message[]>([]);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!question.trim() || isLoading) return;

    const userQuestion = question.trim();
    setQuestion("");
    setError(null);

    // Add user message
    setMessages((prev) => [...prev, { type: "user", content: userQuestion }]);
    setIsLoading(true);

    try {
      const response: AdvisorResponse = await askAdvisor({ question: userQuestion });

      setMessages((prev) => [
        ...prev,
        {
          type: "advisor",
          content: response.answer,
          references: response.references,
        },
      ]);
    } catch (err) {
      setError("Failed to get a response. Please try again.");
      setMessages((prev) => [
        ...prev,
        {
          type: "advisor",
          content:
            "I'm sorry, I couldn't process your question. Please try again or rephrase your question.",
        },
      ]);
    } finally {
      setIsLoading(false);
    }
  };

  const exampleQuestions = [
    "Which parts have the largest backlog?",
    "Which parts have insufficient stock?",
    "Which references need the most attention?",
    "Which references have the greatest adjusted need?",
    "Summarize planned versus reported production",
  ];

  const handleExampleClick = (example: string) => {
    setQuestion(example);
  };

  return (
    <section className="panel overflow-hidden">
      <div className="border-b border-border px-4 py-3.5">
        <div className="flex items-center gap-2">
          <Sparkles className="h-5 w-5 text-primary" />
          <h2 className="text-sm font-semibold tracking-tight text-foreground">
            AI Production Advisor
          </h2>
        </div>
        <p className="mt-1 text-xs text-muted-foreground">
          Ask questions about production, stock, and risk analysis
        </p>
      </div>

      <div className="p-4 space-y-4">
        {/* Example questions */}
        {messages.length === 0 && (
          <div className="space-y-2">
            <p className="text-xs text-muted-foreground mb-3">Try asking:</p>
            <div className="flex flex-wrap gap-2">
              {exampleQuestions.map((example) => (
                <Button
                  key={example}
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => handleExampleClick(example)}
                  className="h-8 text-xs"
                >
                  {example}
                </Button>
              ))}
            </div>
          </div>
        )}

        {/* Messages */}
        <div className="space-y-4 max-h-[400px] overflow-y-auto">
          {messages.map((msg, idx) => (
            <div
              key={idx}
              className={cn("flex gap-3", msg.type === "user" ? "justify-end" : "justify-start")}
            >
              {msg.type === "advisor" && (
                <div className="flex-shrink-0 h-8 w-8 rounded-full bg-primary-soft flex items-center justify-center">
                  <Sparkles className="h-4 w-4 text-primary" />
                </div>
              )}
              <Card
                className={cn(
                  "max-w-[80%] p-3",
                  msg.type === "user"
                    ? "bg-primary text-primary-foreground"
                    : "bg-surface border-border",
                )}
              >
                <div className="text-sm whitespace-pre-wrap">{msg.content}</div>
                {msg.type === "advisor" && msg.references && msg.references.length > 0 && (
                  <div className="mt-3 pt-3 border-t border-border">
                    <p className="text-[11px] font-semibold text-muted-foreground mb-1">
                      References:
                    </p>
                    <ul className="text-[11px] text-muted-foreground space-y-0.5">
                      {msg.references.map((ref, refIdx) => (
                        <li key={refIdx}>• {ref}</li>
                      ))}
                    </ul>
                  </div>
                )}
              </Card>
            </div>
          ))}
          {isLoading && (
            <div className="flex gap-3 justify-start">
              <div className="flex-shrink-0 h-8 w-8 rounded-full bg-primary-soft flex items-center justify-center">
                <Sparkles className="h-4 w-4 text-primary animate-pulse" />
              </div>
              <Card className="bg-surface border-border p-3">
                <div className="text-sm text-muted-foreground">Thinking...</div>
              </Card>
            </div>
          )}
        </div>

        {/* Input */}
        <form onSubmit={handleSubmit} className="flex gap-2">
          <Input
            placeholder="Ask a question about production..."
            value={question}
            onChange={(e) => setQuestion(e.target.value)}
            disabled={isLoading}
            className="flex-1"
          />
          <Button type="submit" disabled={isLoading || !question.trim()}>
            <Send className="h-4 w-4" />
          </Button>
        </form>

        {error && (
          <div className="flex items-center gap-2 text-xs text-critical">
            <AlertCircle className="h-4 w-4" />
            {error}
          </div>
        )}
      </div>
    </section>
  );
}
