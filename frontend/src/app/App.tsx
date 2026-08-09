import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import {
  Alert,
  Button,
  ConfigProvider,
  Layout,
  Skeleton,
  Space,
  Typography,
} from "antd";
import { lazy, Suspense, useState } from "react";
import { BrowserRouter, Link, Route, Routes } from "react-router";
import { HomePage } from "@/pages/HomePage";
import { SessionProvider, useSession } from "@/shared/session/SessionContext";
import { StatusBadge } from "@/shared/ui/status/StatusBadge";
import { ringFlowTheme } from "@/shared/ui/theme";

const { Header, Content } = Layout;
const BomWorkspacePage = lazy(async () => {
  const module = await import("@/pages/BomWorkspacePage");
  return { default: module.BomWorkspacePage };
});

export function App() {
  const [queryClient] = useState(
    () =>
      new QueryClient({
        defaultOptions: {
          queries: { retry: false, staleTime: 30_000 },
          mutations: { retry: false },
        },
      }),
  );

  return (
    <ConfigProvider theme={ringFlowTheme}>
      <QueryClientProvider client={queryClient}>
        <BrowserRouter>
          <SessionProvider>
            <ApplicationShell />
          </SessionProvider>
        </BrowserRouter>
      </QueryClientProvider>
    </ConfigProvider>
  );
}

function ApplicationShell() {
  const { state, signIn } = useSession();
  return (
    <Layout className="app-shell">
      <Header className="app-header">
        <Link to="/" className="brand-link">
          <Typography.Title level={3}>RingFlow</Typography.Title>
        </Link>
        <Space>
          {state.status === "authenticated" && (
            <Typography.Text>{state.session.user.displayName}</Typography.Text>
          )}
          <StatusBadge
            status={
              state.status === "authenticated" ? "COMPLETE" : "INCOMPLETE"
            }
          />
        </Space>
      </Header>
      <Content className="app-content">
        {state.status === "loading" && <Skeleton active />}
        {state.status === "unauthenticated" && (
          <div className="center-state">
            <Typography.Title level={2}>
              连接 RingFlow 联调环境
            </Typography.Title>
            <Typography.Paragraph type="secondary">
              本地和 integration profile 使用受控测试身份；生产环境将进入飞书
              OAuth。
            </Typography.Paragraph>
            <Button type="primary" onClick={signIn}>
              使用飞书登录
            </Button>
          </div>
        )}
        {state.status === "error" && (
          <Alert
            type="error"
            showIcon
            title="会话加载失败"
            description={
              state.correlationId
                ? `问题编号：${state.correlationId}`
                : "请稍后重试"
            }
          />
        )}
        {state.status === "authenticated" && (
          <Routes>
            <Route path="/" element={<HomePage session={state.session} />} />
            <Route
              path="/projects/:projectId/builds/:buildId/bom"
              element={
                <Suspense fallback={<Skeleton active />}>
                  <BomWorkspacePage />
                </Suspense>
              }
            />
            <Route
              path="*"
              element={
                <Alert
                  type="warning"
                  showIcon
                  title="页面不存在"
                  description="请返回项目首页。"
                />
              }
            />
          </Routes>
        )}
      </Content>
    </Layout>
  );
}
