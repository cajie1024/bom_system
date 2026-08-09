import type { Meta, StoryObj } from "@storybook/react-vite";
import { StatusBadge } from "./StatusBadge";

const meta = {
  title: "Foundation/StatusBadge",
  component: StatusBadge,
  args: {
    status: "INCOMPLETE",
  },
} satisfies Meta<typeof StatusBadge>;

export default meta;
type Story = StoryObj<typeof meta>;

export const Incomplete: Story = {};

export const UnknownWireValue: Story = {
  args: {
    status: "NEW_SERVER_VALUE",
  },
};
