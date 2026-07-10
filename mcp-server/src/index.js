#!/usr/bin/env node
import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StdioServerTransport } from "@modelcontextprotocol/sdk/server/stdio.js";
import { TOOLS_BY_AGENT } from "./tools.js";
import { invokeGateway } from "./gatewayClient.js";

const agentId = process.env.SENTINEL_AGENT_ID;
const gatewayUrl = process.env.SENTINEL_GATEWAY_URL ?? "http://localhost:8081";

if (!agentId) {
  console.error("SENTINEL_AGENT_ID 환경변수가 필요합니다 (예: log-investigator).");
  process.exit(1);
}

const tools = TOOLS_BY_AGENT[agentId];
if (!tools) {
  console.error(
    `알 수 없는 agentId: ${agentId} (지원: ${Object.keys(TOOLS_BY_AGENT).join(", ")})`
  );
  process.exit(1);
}

const server = new McpServer({
  name: `sentinel-room-gateway-${agentId}`,
  version: "0.1.0",
});

for (const tool of tools) {
  server.registerTool(
    tool.name,
    { description: tool.description, inputSchema: tool.shape },
    async (args) => {
      const result = await invokeGateway(gatewayUrl, agentId, tool.name, args);
      return {
        content: [{ type: "text", text: JSON.stringify(result, null, 2) }],
      };
    }
  );
}

const transport = new StdioServerTransport();
await server.connect(transport);
