import { Tag } from "antd";

export type PresentationStatus =
  "READY" | "IN_PROGRESS" | "INCOMPLETE" | "STALE" | "CONFLICTED" | "UNKNOWN";

interface StatusPresentation {
  readonly color: string;
  readonly label: string;
}

const presentationByStatus: Record<PresentationStatus, StatusPresentation> = {
  READY: { color: "success", label: "已齐套" },
  IN_PROGRESS: { color: "processing", label: "进行中" },
  INCOMPLETE: { color: "warning", label: "信息不完整" },
  STALE: { color: "default", label: "数据已过期" },
  CONFLICTED: { color: "error", label: "存在冲突" },
  UNKNOWN: { color: "default", label: "未知状态" },
};

export interface StatusBadgeProps {
  readonly status: string;
}

export function StatusBadge({ status }: StatusBadgeProps) {
  const normalizedStatus = isPresentationStatus(status) ? status : "UNKNOWN";
  const presentation = presentationByStatus[normalizedStatus];

  return <Tag color={presentation.color}>{presentation.label}</Tag>;
}

function isPresentationStatus(status: string): status is PresentationStatus {
  return Object.hasOwn(presentationByStatus, status);
}
