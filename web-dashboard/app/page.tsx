import PublicPreview from "@/components/PublicPreview";
import SituationWorkspace from "@/components/SituationWorkspace";

export default function DashboardPage() {
  return process.env.NEXT_PUBLIC_READ_ONLY_PREVIEW === "true" ? <PublicPreview /> : <SituationWorkspace />;
}
