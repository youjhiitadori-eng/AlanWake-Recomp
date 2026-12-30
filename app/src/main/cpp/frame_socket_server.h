#pragma once
#include "frame_stream_io.h"
#include <atomic>
#include <cerrno>
#include <cstddef>
#include <cstring>
#include <string>
#include <thread>
#include <mutex>
#include <poll.h>
#include <sys/socket.h>
#include <sys/types.h>
#include <sys/un.h>
#include <unistd.h>

namespace wake {
// Receives WDRG frames from a local process through an Android abstract
// Unix-domain socket. The FrameIngress and its renderer must outlive this server.
class FrameSocketServer {
    FrameIngress& ingress_;
    std::atomic<int> listenFd_{-1};
    std::atomic<int> clientFd_{-1};
    std::mutex clientMutex_;
    std::atomic<bool> stopping_{false};
    std::thread worker_;

    void run() {
        while (!stopping_.load()) {
            const int listener = listenFd_.load();
            if (listener < 0) break;
            pollfd ready{listener, POLLIN, 0};
            const int polled = ::poll(&ready, 1, 250);
            if (stopping_.load()) break;
            if (polled == 0 || (polled < 0 && errno == EINTR)) continue;
            if (polled < 0 || (ready.revents & (POLLERR | POLLHUP | POLLNVAL))) break;
            if ((ready.revents & POLLIN) == 0) continue;
            int client = ::accept(listener, nullptr, nullptr);
            if (client < 0) {
                if (stopping_.load()) break;
                if (errno == EINTR || errno == EAGAIN || errno == EWOULDBLOCK) continue;
                continue;
            }
            // Abstract sockets have no filesystem permissions. Restrict clients
            // to this app's UID so unrelated local apps cannot inject frames.
            ucred credentials{};
            socklen_t credentialsLength = sizeof(credentials);
            if (::getsockopt(client, SOL_SOCKET, SO_PEERCRED,
                    &credentials, &credentialsLength) != 0 ||
                credentials.uid != ::getuid()) {
                ::close(client);
                continue;
            }
            { std::lock_guard<std::mutex> lock(clientMutex_); clientFd_.store(client); }
            if (stopping_.load()) {
                ::shutdown(client, SHUT_RDWR);
            } else {
                (void)readFrameStream(client, ingress_);
                ingress_.reset();
            }
            {
                std::lock_guard<std::mutex> lock(clientMutex_);
                if (clientFd_.load() == client) {
                    clientFd_.store(-1);
                    ::shutdown(client, SHUT_RDWR);
                    ::close(client);
                }
            }
        }
    }

public:
    explicit FrameSocketServer(FrameIngress& ingress) : ingress_(ingress) {}
    FrameSocketServer(const FrameSocketServer&) = delete;
    FrameSocketServer& operator=(const FrameSocketServer&) = delete;
    ~FrameSocketServer() { stop(); }

    // name is exposed to the runtime as an abstract socket name (no filesystem path).
    bool start(const std::string& name) {
        if (worker_.joinable() || name.empty() || name.size() >= sizeof(((sockaddr_un*)nullptr)->sun_path))
            return false;
        for (unsigned char ch : name) {
            if (ch == 0 || ch == '/' || ch == '\\') return false;
        }
        int fd = ::socket(AF_UNIX, SOCK_STREAM, 0);
        if (fd < 0) return false;
        sockaddr_un address{};
        address.sun_family = AF_UNIX;
        address.sun_path[0] = '\0';
        std::memcpy(address.sun_path + 1, name.data(), name.size());
        const socklen_t length = static_cast<socklen_t>(
                offsetof(sockaddr_un, sun_path) + 1 + name.size());
        if (::bind(fd, reinterpret_cast<sockaddr*>(&address), length) != 0 ||
            ::listen(fd, 1) != 0) {
            ::close(fd);
            return false;
        }
        stopping_.store(false);
        listenFd_.store(fd);
        try {
            worker_ = std::thread([this] { run(); });
        } catch (...) {
            listenFd_.store(-1);
            ::close(fd);
            return false;
        }
        return true;
    }

    void stop() {
        if (!worker_.joinable()) return;
        stopping_.store(true);
        {
            std::lock_guard<std::mutex> lock(clientMutex_);
            const int client = clientFd_.load();
            if (client >= 0) ::shutdown(client, SHUT_RDWR);
        }
        worker_.join();
        const int listener = listenFd_.exchange(-1);
        if (listener >= 0) ::close(listener);
    }
};
}
