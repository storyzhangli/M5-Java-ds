package com.zl.d62.mcp;

import io.modelcontextprotocol.server.transport.HttpServletStreamableServerTransportProvider;
import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * R02｜代次归属：D62 执行轮新增主源码件（§14 D-13 甲，用户「全部走推荐」；本代第 2 枚新增件，
 * 仍在上限 3 件内）。承载需求②「相同请求错误语义一致」中唯一落在判定权威之外的一格：
 * 非法帧在传输层（SDK {@code HttpServletStreamableServerTransportProvider#doPost}）失败时的
 * 对外错误体。
 *
 * <p><b>实测缺陷（DEF-D62-01＝D61 DEF-D61-02 在本代复现）</b>：S33 臂原文
 * （{@code docs\evidence\D62\demo\frames\10-illegal-frame.json}）显示 HTTP 400 响应体为
 * <b>整棵 Throwable 的 Jackson 序列化结果</b>（{@code cause/stackTrace/message/suppressed/
 * localizedMessage} 五键，实测长度 11480 字符），内含 SDK 类的文件名·行号·方法名与解析器
 * 报错原文。这与本项目在治理面已经承诺的「只出机器码，不出堆栈」（
 * {@code ToolInvokeController} 响应纪律、{@code CatalogBackedToolCallback} L230 注释）直接冲突，
 * 也使三面错误语义不可对齐，故本代立项整改。</p>
 *
 * <p><b>最小面形制（为何是包装 servlet 而非改前代件）</b>：任务书 D-13 甲授权形态为
 * 「新增件 或 改 {@code McpServerTransportConfiguration}」，不含改 {@code AuthContextFilter}
 * 与 SDK；且泄漏发生在 SDK 写出时刻，只有位于其上游、又能完全掌控响应对象的层才能改写。
 * 因此本件以 <b>委托 servlet</b> 形式包住既有 transport bean：转发全部请求，只在
 * 「状态码 ≥ 400 且响应尚未真正发出」时把错误体替换为固定 JSON-RPC 错误帧，
 * 堆栈改记服务端日志（不外显）。其余路径逐字透传，零语义变更。</p>
 *
 * <p><b>流式安全（关键设计）</b>：STREAMABLE 的正常应答可能是 {@code text/event-stream}
 * 分帧推送，绝不能被缓冲吞掉。故本件采用「<i>先缓冲、满足任一逃逸条件立即转直通</i>」：
 * ① 响应已提交（{@code isCommitted}）；② 内容类型含 {@code text/event-stream}；
 * ③ 显式 {@code flushBuffer()}／{@code sendError}；④ 缓冲超过 {@link #BUFFER_CAP} 字节。
 * 任一命中即把已缓冲字节按序推给真实流并进入直通模式，此后不再改写。</p>
 *
 * <p><b>关联不变量</b>：I2 判定权威唯一（本件不产生任何 {@code ToolStatus}/{@code reasonCode}
 * 判定，只处理传输层错误体形状）；I9 在册事实更正——整改后本代文档方可写「非法帧错误体已
 * 收敛为固定帧」，且仅指 MCP 传输面 4xx，不含其它面。</p>
 */
public final class McpErrorBodySanitizingServlet extends HttpServlet {

    private static final Logger LOG = LoggerFactory.getLogger(McpErrorBodySanitizingServlet.class);

    private static final long serialVersionUID = 1L;

    /** 对外唯一稳定错误帧（与 {@code AuthContextFilter} 的拒绝帧同形制，无细节、无回显）。 */
    static final String STABLE_ERROR_BODY =
            "{\"jsonrpc\":\"2.0\",\"id\":null,\"error\":{\"code\":-32600,\"message\":\"invalid request\"}}";

    /**
     * 泄漏标记（判据源：S33 实测错误体原文键集与 SDK 帧名，非推测）。
     * 命中任一即改写；未命中的 4xx 原样透传，避免把既有业务错误帧改成通用帧。
     */
    private static final List<String> LEAK_MARKERS = List.of(
            "stackTrace", "\"className\"", "\"fileName\"", "\"lineNumber\"",
            "\"localizedMessage\"", "\"suppressed\"",
            "io.modelcontextprotocol", "org.springframework", "java.lang.", "\tat ", "Caused by:");

    /** 缓冲上限：超过即转直通（错误体实测最者为 11 KB 量级，64 KB 足够且远小于流式响应）。 */
    private static final int BUFFER_CAP = 64 * 1024;

    private final HttpServletStreamableServerTransportProvider delegate;

    public McpErrorBodySanitizingServlet(HttpServletStreamableServerTransportProvider delegate) {
        this.delegate = delegate;
    }

    @Override
    public void init(ServletConfig config) throws ServletException {
        super.init(config);
        // 委托件不再由容器实例化，其 ServletConfig/ServletContext 须由本件显式补喂，
        // 否则 SDK 内部取 getServletContext() 会为 null（GenericServlet.init 仅赋值，可安全重复调）。
        delegate.init(config);
    }

    @Override
    public void destroy() {
        try {
            delegate.destroy();
        } finally {
            super.destroy();
        }
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        SanitizingResponse wrapped = new SanitizingResponse(resp);
        try {
            delegate.service(req, wrapped);
        } catch (RuntimeException | ServletException | IOException ex) {
            // 委托件把异常抛出（未自行写响应）：堆栈只进服务端日志，对外给固定帧。
            LOG.warn("d62_mcp_transport_exception type={} message={} passthrough={}",
                    ex.getClass().getName(), brief(ex.getMessage()), wrapped.passthrough);
            if (wrapped.passthrough || resp.isCommitted()) {
                throw ex;
            }
            wrapped.discardBuffer();
            writeStable(resp, HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        int status = wrapped.getStatus();
        if (status >= 400 && !wrapped.passthrough && !resp.isCommitted()) {
            String body = wrapped.bufferedText();
            String marker = firstMarker(body);
            if (marker != null) {
                LOG.info("d62_mcp_error_body_sanitized status={} rawLen={} marker={} clientLen={}",
                        status, body.length(), marker, STABLE_ERROR_BODY.length());
                wrapped.discardBuffer();
                writeStable(resp, status);
                return;
            }
        }
        wrapped.releaseBuffered();
    }

    private void writeStable(HttpServletResponse resp, int status) throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json;charset=UTF-8");
        byte[] out = STABLE_ERROR_BODY.getBytes(StandardCharsets.UTF_8);
        resp.setContentLength(out.length);
        resp.getOutputStream().write(out);
        resp.getOutputStream().flush();
    }

    private static String firstMarker(String body) {
        for (String marker : LEAK_MARKERS) {
            if (body.contains(marker)) {
                return marker;
            }
        }
        return null;
    }

    private static String brief(String s) {
        return s == null || s.length() <= 160 ? s : s.substring(0, 160) + "...";
    }

    /**
     * 缓冲型响应包装：未直通前写入进内存，直通后一律落真实流。
     */
    private static final class SanitizingResponse extends HttpServletResponseWrapper {

        private final ByteArrayOutputStream buffer = new ByteArrayOutputStream(4096);
        private final HttpServletResponse raw;
        private boolean passthrough;
        private boolean usingOutputStream;
        private boolean usingWriter;
        private PrintWriter writer;

        SanitizingResponse(HttpServletResponse response) {
            super(response);
            this.raw = response;
        }

        @Override
        public ServletOutputStream getOutputStream() throws IOException {
            if (usingWriter) {
                throw new IllegalStateException("getWriter() 已被调用");
            }
            usingOutputStream = true;
            if (passthrough) {
                return raw.getOutputStream();
            }
            return new BufferingOutputStream();
        }

        @Override
        public PrintWriter getWriter() throws IOException {
            if (usingOutputStream) {
                throw new IllegalStateException("getOutputStream() 已被调用");
            }
            usingWriter = true;
            if (writer == null) {
                String enc = getCharacterEncoding();
                java.nio.charset.Charset cs = (enc == null || enc.isEmpty())
                        ? StandardCharsets.UTF_8
                        : java.nio.charset.Charset.forName(enc);
                writer = new PrintWriter(new java.io.OutputStreamWriter(new BufferingOutputStream(), cs), true);
            }
            return writer;
        }

        @Override
        public void setContentType(String type) {
            super.setContentType(type);
            if (type != null && type.toLowerCase(java.util.Locale.ROOT).contains("text/event-stream")) {
                // 流式应答：立即直通，禁止缓冲（否则 SSE 分帧会被压成一次性响应）。
                switchToPassthrough();
            }
        }

        @Override
        public void setHeader(String name, String value) {
            super.setHeader(name, value);
            maybeEscape(name, value);
        }

        @Override
        public void addHeader(String name, String value) {
            super.addHeader(name, value);
            maybeEscape(name, value);
        }

        private void maybeEscape(String name, String value) {
            if (!passthrough && "Content-Type".equalsIgnoreCase(name) && value != null
                    && value.toLowerCase(java.util.Locale.ROOT).contains("text/event-stream")) {
                switchToPassthrough();
            }
        }

        @Override
        public void flushBuffer() throws IOException {
            if (passthrough) {
                raw.flushBuffer();
                return;
            }
            // 调用方要求刷新＝要立刻可见，缓冲语义让位于直通。
            switchToPassthrough();
            raw.flushBuffer();
        }

        @Override
        public void sendError(int sc, String msg) throws IOException {
            switchToPassthrough();
            raw.sendError(sc, msg);
        }

        @Override
        public void sendError(int sc) throws IOException {
            switchToPassthrough();
            raw.sendError(sc);
        }

        @Override
        public void sendRedirect(String location) throws IOException {
            switchToPassthrough();
            raw.sendRedirect(location);
        }

        @Override
        public void reset() {
            buffer.reset();
            passthrough = false;
            raw.reset();
        }

        @Override
        public void resetBuffer() {
            buffer.reset();
            raw.resetBuffer();
        }

        @Override
        public boolean isCommitted() {
            return raw.isCommitted();
        }

        String bufferedText() {
            return buffer.toString(StandardCharsets.UTF_8);
        }

        void discardBuffer() {
            buffer.reset();
        }

        /** 正常出口：把缓冲内容按序交给真实流（未改写时等价于逐字透传）。 */
        void releaseBuffered() throws IOException {
            if (passthrough) {
                raw.flushBuffer();
                return;
            }
            if (writer != null) {
                writer.flush();
            }
            byte[] bytes = buffer.toByteArray();
            buffer.reset();
            passthrough = true;
            if (bytes.length > 0) {
                raw.getOutputStream().write(bytes);
            }
            raw.flushBuffer();
        }

        private void switchToPassthrough() {
            if (passthrough) {
                return;
            }
            passthrough = true;
            try {
                if (writer != null) {
                    writer.flush();
                }
                byte[] bytes = buffer.toByteArray();
                buffer.reset();
                if (bytes.length > 0) {
                    raw.getOutputStream().write(bytes);
                    raw.flushBuffer();
                }
            } catch (IOException e) {
                LOG.warn("d62_mcp_sse_passthrough_flush_failed type={}", e.getClass().getName());
            }
        }

        private final class BufferingOutputStream extends ServletOutputStream {

            private boolean escaped;

            @Override
            public void write(int b) throws IOException {
                if (passthrough || escaped) {
                    raw.getOutputStream().write(b);
                    return;
                }
                buffer.write(b);
                if (buffer.size() > BUFFER_CAP) {
                    escaped = true;
                    switchToPassthrough();
                    raw.getOutputStream().write(b);
                }
            }

            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                if (passthrough || escaped) {
                    raw.getOutputStream().write(b, off, len);
                    return;
                }
                if (buffer.size() + len > BUFFER_CAP) {
                    escaped = true;
                    switchToPassthrough();
                    raw.getOutputStream().write(b, off, len);
                    return;
                }
                buffer.write(b, off, len);
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setWriteListener(WriteListener listener) {
                // 同步写出模式，容器异步写不在本端面使用；仍需按契约注册，避免 SDK 侧空指针。
                LOG.debug("d62_mcp_write_listener_registered");
            }

            @Override
            public void flush() throws IOException {
                if (passthrough || escaped) {
                    raw.getOutputStream().flush();
                }
            }

            @Override
            public void close() throws IOException {
                if (!passthrough && !escaped) {
                    // 委托件关闭流：视为写出完成，交由 service 收尾统一放行。
                    return;
                }
                raw.getOutputStream().close();
            }
        }
    }
}
