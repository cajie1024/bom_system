import {
  createContext,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import {
  ApiClientError,
  apiClient,
  type Capability,
  type SessionProjection,
} from "@/shared/api/client";

type SessionState =
  | { readonly status: "loading" }
  | { readonly status: "authenticated"; readonly session: SessionProjection }
  | { readonly status: "unauthenticated" }
  | { readonly status: "error"; readonly correlationId?: string };

interface SessionContextValue {
  readonly state: SessionState;
  readonly signIn: () => void;
  readonly hasCapability: (
    capability: Capability,
    projectId?: string,
  ) => boolean;
}

const SessionContext = createContext<SessionContextValue | undefined>(
  undefined,
);

export function SessionProvider({
  children,
}: {
  readonly children: ReactNode;
}) {
  const [state, setState] = useState<SessionState>({ status: "loading" });

  useEffect(() => {
    const controller = new AbortController();
    apiClient
      .getSession({ signal: controller.signal })
      .then((session) => {
        setState({ status: "authenticated", session });
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) return;
        if (error instanceof ApiClientError && error.problem.status === 401) {
          setState({ status: "unauthenticated" });
          return;
        }
        setState({
          status: "error",
          ...(error instanceof ApiClientError && error.problem.correlationId
            ? { correlationId: error.problem.correlationId }
            : {}),
        });
      });
    return () => {
      controller.abort();
    };
  }, []);

  const value = useMemo<SessionContextValue>(
    () => ({
      state,
      signIn: () => {
        const returnTo = `${window.location.pathname}${window.location.search}${window.location.hash}`;
        window.location.assign(
          `/oauth/feishu/login?returnTo=${encodeURIComponent(returnTo)}`,
        );
      },
      hasCapability: (capability, projectId) => {
        if (state.status !== "authenticated") return false;
        if (!projectId)
          return state.session.platformCapabilities.includes(capability);
        return (
          state.session.memberships
            .find((membership) => membership.projectId === projectId)
            ?.capabilities.includes(capability) ?? false
        );
      },
    }),
    [state],
  );

  return (
    <SessionContext.Provider value={value}>{children}</SessionContext.Provider>
  );
}

export function useSession(): SessionContextValue {
  const context = useContext(SessionContext);
  if (!context)
    throw new Error("useSession must be used inside SessionProvider");
  return context;
}

export function capabilityPresentation(
  allowed: boolean,
  sensitivity: "normal" | "sensitive",
): "allowed" | "disabled" | "hidden" {
  if (allowed) return "allowed";
  return sensitivity === "sensitive" ? "hidden" : "disabled";
}
