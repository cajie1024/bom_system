import type { Preview } from "@storybook/react-vite";
import { ConfigProvider } from "antd";
import { ringFlowTheme } from "../src/shared/ui/theme";
import "../src/styles/global.css";

const preview: Preview = {
  decorators: [
    (Story) => (
      <ConfigProvider theme={ringFlowTheme}>
        <Story />
      </ConfigProvider>
    ),
  ],
  parameters: {
    controls: { expanded: true },
  },
};

export default preview;
