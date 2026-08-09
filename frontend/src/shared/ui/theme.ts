import type { ThemeConfig } from "antd";

export const ringFlowTheme: ThemeConfig = {
  token: {
    colorPrimary: "#2457d6",
    colorSuccess: "#177245",
    colorWarning: "#9a6700",
    colorError: "#b42318",
    colorInfo: "#2457d6",
    colorBgLayout: "#f5f7fa",
    colorText: "#172033",
    borderRadius: 8,
    fontFamily:
      'Inter, "PingFang SC", "Microsoft YaHei", system-ui, -apple-system, sans-serif',
  },
  components: {
    Layout: {
      headerBg: "#ffffff",
    },
  },
};
