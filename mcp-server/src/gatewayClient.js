export async function invokeGateway(gatewayUrl, agentId, toolName, { incidentId, ...params }) {
  const response = await fetch(`${gatewayUrl}/mcp/invoke`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ agentId, incidentId, toolName, params }),
  });

  const text = await response.text();
  let body;
  try {
    body = JSON.parse(text);
  } catch {
    body = { raw: text };
  }

  if (!response.ok) {
    return { error: true, status: response.status, body };
  }

  return body;
}
