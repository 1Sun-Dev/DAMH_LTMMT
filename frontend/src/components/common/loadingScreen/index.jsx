export default function LoadingScreen({ children }) {
  return <p className="grid h-dvh place-items-center text-ui text-fg-muted" role="status">{children}</p>;
}
