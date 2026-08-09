import { useQuery } from "@tanstack/react-query";
import {
  Alert,
  Card,
  Empty,
  List,
  Skeleton,
  Space,
  Tag,
  Typography,
} from "antd";
import { Link } from "react-router";
import { apiClient, type SessionProjection } from "@/shared/api/client";

export function HomePage({ session }: { readonly session: SessionProjection }) {
  if (session.memberships.length === 0) {
    return <Empty description="当前身份没有可访问的项目" />;
  }
  return (
    <section className="page-stack">
      <div>
        <Typography.Title level={1}>项目工作台</Typography.Title>
        <Typography.Paragraph type="secondary">
          选择 Build 开始前后端 BOM 联调。所有权限来自当前服务端 Session。
        </Typography.Paragraph>
      </div>
      <div className="project-grid">
        {session.memberships.map((membership) => (
          <Card key={membership.projectId} title={membership.projectName}>
            <Space orientation="vertical" className="full-width">
              <Space wrap>
                <Tag>{membership.role}</Tag>
                <Tag>{membership.grade}</Tag>
              </Space>
              <BuildList projectId={membership.projectId} />
            </Space>
          </Card>
        ))}
      </div>
    </section>
  );
}

function BuildList({ projectId }: { readonly projectId: string }) {
  const query = useQuery({
    queryKey: ["projects", projectId, "builds"],
    queryFn: ({ signal }) => apiClient.listBuilds(projectId, { signal }),
  });
  if (query.isPending) return <Skeleton active paragraph={{ rows: 2 }} />;
  if (query.isError)
    return <Alert type="error" showIcon title="Build 加载失败" />;
  return (
    <List
      locale={{ emptyText: "没有活动 Build" }}
      dataSource={query.data}
      renderItem={(build) => (
        <List.Item
          actions={[
            <Link
              key="bom"
              to={`/projects/${projectId}/builds/${build.id}/bom`}
            >
              打开 BOM
            </Link>,
          ]}
        >
          <List.Item.Meta
            title={`${build.code} · ${build.name}`}
            description={`目标日期 ${build.targetDate}`}
          />
        </List.Item>
      )}
    />
  );
}
