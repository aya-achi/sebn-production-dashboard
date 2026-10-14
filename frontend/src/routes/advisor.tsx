import { createFileRoute } from "@tanstack/react-router";
import { DashboardShell } from "@/components/dashboard/DashboardShell";
import { AdvisorPanel } from "@/components/dashboard/AdvisorPanel";

export const Route = createFileRoute("/advisor")({
  head: () => ({
    meta: [
      { title: "AI Production Advisor | SEBN Production Dashboard" },
      {
        name: "description",
        content:
          "Ask natural language questions about production, stock levels, and risk analysis. Get data-grounded answers and recommendations.",
      },
      { property: "og:title", content: "AI Production Advisor | SEBN Production Dashboard" },
      {
        property: "og:description",
        content: "Interactive Q&A for production insights using rule-based analysis.",
      },
    ],
  }),
  component: AdvisorPage,
});

function AdvisorPage() {
  return (
    <DashboardShell
      title="AI Production Advisor"
      subtitle="Ask questions about production, stock, and risk analysis to get data-grounded insights."
    >
      <AdvisorPanel />
    </DashboardShell>
  );
}
