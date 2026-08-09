import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  Alert,
  Button,
  Card,
  Descriptions,
  Drawer,
  Form,
  Input,
  InputNumber,
  Modal,
  Popconfirm,
  Space,
  Tag,
  Typography,
} from "antd";
import { useEffect, useMemo, useState } from "react";
import { Link, useParams, useSearchParams } from "react-router";
import {
  ApiClientError,
  apiClient,
  type BomOccurrence,
  type ValidationResult,
} from "@/shared/api/client";
import {
  RingFlowDataGrid,
  type GridColumn,
} from "@/shared/grid/RingFlowDataGrid";
import { StatusBadge } from "@/shared/ui/status/StatusBadge";

interface AddValues {
  readonly partRef: string;
  readonly displayName: string;
  readonly quantity: number;
  readonly unit: string;
}

interface EditValues {
  readonly displayName: string;
  readonly quantity: number;
  readonly unit: string;
}

export function BomWorkspacePage() {
  const { projectId, buildId } = useParams();
  const [searchParams, setSearchParams] = useSearchParams();
  const bomVersionId = searchParams.get("version") ?? undefined;
  const queryClient = useQueryClient();
  const [selectedId, setSelectedId] = useState<string>();
  const [addOpen, setAddOpen] = useState(false);
  const [validation, setValidation] = useState<ValidationResult>();
  const [addForm] = Form.useForm<AddValues>();
  const [editForm] = Form.useForm<EditValues>();

  if (!projectId || !buildId)
    throw new Error("Project and Build route parameters are required");
  const workspaceKey = [
    "bom-workspace",
    projectId,
    buildId,
    bomVersionId ?? "current",
  ] as const;
  const workspace = useQuery({
    queryKey: workspaceKey,
    queryFn: ({ signal }) =>
      apiClient.getBomWorkspace(projectId, buildId, bomVersionId, { signal }),
  });
  const selected = workspace.data?.occurrences.find(
    (item) => item.id === selectedId,
  );

  useEffect(() => {
    if (!selected) return;
    editForm.setFieldsValue({
      displayName: selected.displayName,
      quantity: selected.quantity,
      unit: selected.unit,
    });
  }, [editForm, selected]);

  const refresh = async () => {
    setValidation(undefined);
    await queryClient.invalidateQueries({
      queryKey: ["bom-workspace", projectId, buildId],
    });
  };

  const addMutation = useMutation({
    mutationFn: (values: AddValues) => {
      if (!workspace.data) throw new Error("Workspace is not loaded");
      return apiClient.addOccurrence(
        projectId,
        buildId,
        workspace.data.bomVersion.id,
        {
          parentId: selected?.id ?? null,
          ...values,
          baseVersion: workspace.data.bomVersion.rowVersion,
        },
      );
    },
    onSuccess: async (result) => {
      setSelectedId(result.occurrenceId);
      setAddOpen(false);
      addForm.resetFields();
      await refresh();
    },
  });

  const editMutation = useMutation({
    mutationFn: (values: EditValues) => {
      if (!workspace.data || !selected)
        throw new Error("Select an occurrence first");
      return apiClient.updateOccurrence(
        projectId,
        buildId,
        workspace.data.bomVersion.id,
        selected.id,
        {
          ...values,
          occurrenceVersion: selected.rowVersion,
          baseVersion: workspace.data.bomVersion.rowVersion,
        },
      );
    },
    onSuccess: refresh,
  });

  const removeMutation = useMutation({
    mutationFn: () => {
      if (!workspace.data || !selected)
        throw new Error("Select an occurrence first");
      return apiClient.removeOccurrence(
        projectId,
        buildId,
        workspace.data.bomVersion.id,
        selected.id,
        selected.rowVersion,
        workspace.data.bomVersion.rowVersion,
      );
    },
    onSuccess: async () => {
      setSelectedId(undefined);
      await refresh();
    },
  });

  const validateMutation = useMutation({
    mutationFn: () => {
      if (!workspace.data) throw new Error("Workspace is not loaded");
      return apiClient.validateBom(
        projectId,
        buildId,
        workspace.data.bomVersion.id,
      );
    },
    onSuccess: setValidation,
  });

  const publishMutation = useMutation({
    mutationFn: () => {
      if (!workspace.data) throw new Error("Workspace is not loaded");
      return apiClient.publishBom(
        projectId,
        buildId,
        workspace.data.bomVersion.id,
        workspace.data.bomVersion.rowVersion,
      );
    },
    onSuccess: refresh,
  });

  const draftMutation = useMutation({
    mutationFn: () => apiClient.createBomDraft(projectId, buildId),
    onSuccess: async (result) => {
      setSearchParams({ version: result.bomVersionId });
      await queryClient.invalidateQueries({
        queryKey: ["bom-workspace", projectId, buildId],
      });
    },
  });

  const columns = useMemo<readonly GridColumn<BomOccurrence>[]>(
    () => [
      {
        id: "part",
        header: "料号 / 物料",
        width: 320,
        render: (row) => (
          <Space>
            <Typography.Text code>{row.partRef}</Typography.Text>
            <Typography.Text>{row.displayName}</Typography.Text>
          </Space>
        ),
      },
      {
        id: "quantity",
        header: "数量",
        width: 140,
        render: (row) => `${String(row.quantity)} ${row.unit}`,
      },
      {
        id: "readiness",
        header: "完整性",
        width: 150,
        render: (row) => <StatusBadge status={row.readiness} />,
      },
      {
        id: "version",
        header: "行版本",
        width: 100,
        render: (row) => `v${String(row.rowVersion)}`,
      },
    ],
    [],
  );

  if (workspace.isPending) return <Card loading />;
  if (workspace.isError)
    return <ApiError error={workspace.error} title="BOM 工作台加载失败" />;
  const data = workspace.data;
  const mutationError =
    addMutation.error ??
    editMutation.error ??
    removeMutation.error ??
    validateMutation.error ??
    publishMutation.error ??
    draftMutation.error;

  return (
    <section className="page-stack">
      <Space orientation="vertical" size={4}>
        <Link to="/">← 返回项目</Link>
        <Typography.Title level={1}>
          {data.project.name} · {data.build.name}
        </Typography.Title>
        <Space wrap>
          <Tag color="blue">BOM v{data.bomVersion.versionNumber}</Tag>
          <Tag color={data.bomVersion.state === "DRAFT" ? "gold" : "green"}>
            {data.bomVersion.state}
          </Tag>
          <Typography.Text type="secondary">
            基线版本 {data.bomVersion.rowVersion}
          </Typography.Text>
        </Space>
      </Space>

      <Card>
        <Space wrap>
          <Button
            type="primary"
            disabled={!data.actions.canEdit}
            onClick={() => {
              setAddOpen(true);
            }}
          >
            {selected ? "添加子项" : "添加根项"}
          </Button>
          <Button
            onClick={() => {
              validateMutation.mutate();
            }}
            loading={validateMutation.isPending}
          >
            校验 BOM
          </Button>
          <Button
            onClick={() => {
              draftMutation.mutate();
            }}
            loading={draftMutation.isPending}
          >
            新建空白草稿
          </Button>
          <Popconfirm
            title="发布后此 BOM 不可修改，确认继续？"
            onConfirm={() => {
              publishMutation.mutate();
            }}
          >
            <Button
              type="primary"
              disabled={!data.actions.canPublish}
              loading={publishMutation.isPending}
            >
              发布
            </Button>
          </Popconfirm>
          {selected && (
            <Button
              onClick={() => {
                setSelectedId(undefined);
              }}
            >
              取消选择
            </Button>
          )}
        </Space>
      </Card>

      {validation && (
        <Alert
          type={validation.valid ? "success" : "warning"}
          showIcon
          title={validation.valid ? "BOM 校验通过" : "BOM 校验未通过"}
          description={`活动 occurrence：${String(validation.activeOccurrenceCount)}${validation.issues.length ? `；${validation.issues.join("、")}` : ""}`}
        />
      )}
      {mutationError && (
        <ApiError
          error={mutationError}
          title="操作失败，表单和当前焦点已保留"
        />
      )}

      <RingFlowDataGrid
        rows={data.occurrences}
        columns={columns}
        expandedIds={new Set(data.occurrences.map((row) => row.id))}
        selectedIds={selectedId ? new Set([selectedId]) : new Set()}
        onSelect={setSelectedId}
      />

      <Drawer
        title="Occurrence 详情"
        open={Boolean(selected)}
        size={460}
        onClose={() => {
          setSelectedId(undefined);
        }}
      >
        {selected && (
          <Space orientation="vertical" size="large" className="full-width">
            <Descriptions column={1} size="small">
              <Descriptions.Item label="Occurrence ID">
                {selected.id}
              </Descriptions.Item>
              <Descriptions.Item label="料号">
                {selected.partRef}
              </Descriptions.Item>
              <Descriptions.Item label="路径">
                {selected.path}
              </Descriptions.Item>
              <Descriptions.Item label="完整性">
                {selected.readiness}
              </Descriptions.Item>
            </Descriptions>
            <Form
              form={editForm}
              layout="vertical"
              onFinish={(values) => {
                editMutation.mutate(values);
              }}
              disabled={!data.actions.canEdit}
            >
              <Form.Item
                name="displayName"
                label="物料名称"
                rules={[{ required: true }]}
              >
                <Input maxLength={240} />
              </Form.Item>
              <Form.Item
                name="quantity"
                label="数量"
                rules={[{ required: true }]}
              >
                <InputNumber min={0.00000001} className="full-width" />
              </Form.Item>
              <Form.Item name="unit" label="单位" rules={[{ required: true }]}>
                <Input maxLength={32} />
              </Form.Item>
              <Space>
                <Button
                  type="primary"
                  htmlType="submit"
                  loading={editMutation.isPending}
                >
                  保存
                </Button>
                <Popconfirm
                  title="仅允许删除没有活动子项的 occurrence"
                  onConfirm={() => {
                    removeMutation.mutate();
                  }}
                >
                  <Button danger loading={removeMutation.isPending}>
                    删除
                  </Button>
                </Popconfirm>
              </Space>
            </Form>
          </Space>
        )}
      </Drawer>

      <Modal
        title={
          selected ? `在 ${selected.displayName} 下添加` : "添加根 occurrence"
        }
        open={addOpen}
        footer={null}
        onCancel={() => {
          setAddOpen(false);
        }}
        destroyOnHidden
      >
        <Form
          form={addForm}
          layout="vertical"
          initialValues={{ quantity: 1, unit: "EA" }}
          onFinish={(values) => {
            addMutation.mutate(values);
          }}
        >
          <Form.Item name="partRef" label="料号" rules={[{ required: true }]}>
            <Input maxLength={160} />
          </Form.Item>
          <Form.Item
            name="displayName"
            label="物料名称"
            rules={[{ required: true }]}
          >
            <Input maxLength={240} />
          </Form.Item>
          <Form.Item name="quantity" label="数量" rules={[{ required: true }]}>
            <InputNumber min={0.00000001} className="full-width" />
          </Form.Item>
          <Form.Item name="unit" label="单位" rules={[{ required: true }]}>
            <Input maxLength={32} />
          </Form.Item>
          <Button
            type="primary"
            htmlType="submit"
            loading={addMutation.isPending}
          >
            创建 occurrence
          </Button>
        </Form>
      </Modal>
    </section>
  );
}

function ApiError({
  error,
  title,
}: {
  readonly error: unknown;
  readonly title: string;
}) {
  const description =
    error instanceof ApiClientError
      ? `${"code" in error.problem ? error.problem.code : "UNKNOWN_PROBLEM"} · ${"detail" in error.problem ? (error.problem.detail ?? "") : ""}${error.problem.correlationId ? ` · ${error.problem.correlationId}` : ""}`
      : error instanceof Error
        ? error.message
        : "未知错误";
  return (
    <Alert type="error" showIcon title={title} description={description} />
  );
}
