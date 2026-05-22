export function openEventStream(url: string, onMessage: (event: MessageEvent) => void) {
  const source = new EventSource(url)
  source.onmessage = onMessage
  return source
}
