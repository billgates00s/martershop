<template>
  <div class="admin-chat-container">
    <!-- Floating Toggle Button -->
    <div v-if="!isOpen" class="chat-toggle-btn shadow-lg" @click="toggleChat">
      <i class="pi pi-comments"></i>
      <span v-if="totalUnread > 0" class="badge-count">{{ totalUnread }}</span>
    </div>

    <!-- Main Chat Window -->
    <div v-else class="admin-chat-widget shadow-lg">
      <div class="chat-header" @click="toggleChat" style="cursor: pointer;">
        <div class="header-info" @click.stop>
          <img v-if="selectedUser" :src="selectedUser.avatar || 'https://www.w3schools.com/howto/img_avatar.png'" class="avatar" />
          <div class="status-info">
            <span class="name">{{ selectedUser ? selectedUser.name : 'CSKH MasterShop' }}</span>
            <span class="status" v-if="selectedUser"><i class="pi pi-circle-fill online-icon"></i> Đang chat</span>
          </div>
        </div>
        <div class="header-actions">
          <div class="dropdown-menu-container" @click.stop>
            <i class="pi pi-ellipsis-v" @click.stop="showMenu = !showMenu"></i>
            <div v-if="showMenu" class="custom-dropdown shadow" @click.stop>
               <div class="dropdown-item" @click="clearLocalMessages">
                  <i class="pi pi-trash"></i> Xóa tin nhắn
               </div>
               <div class="dropdown-item" @click="reloadHistory">
                  <i class="pi pi-history"></i> Lịch sử tin nhắn
               </div>
            </div>
          </div>
          <i class="pi pi-minus"></i>
          <i class="pi pi-times" @click.stop="() => { isOpen = false; state.selectedChatUserId = null; }"></i>
        </div>
      </div>
      
      <div class="user-selector p-2">
        <select v-model="selectedUserId" class="form-select form-select-sm" @change="handleUserChange">
          <option value="">-- Chọn khách hàng --</option>
          <option v-for="user in onlineUsers" :key="user.id" :value="user.id">
            {{ user.name }} {{ unreadPerUser[user.id] ? `(${unreadPerUser[user.id]})` : '' }}
          </option>
        </select>
      </div>

      <div class="chat-messages" ref="messageContainer">
        <div v-if="!selectedUserId" class="no-chat">
          Vui lòng chọn khách hàng để bắt đầu
        </div>
        <div v-else v-for="(msg, index) in filteredMessages" :key="index" :class="['message-wrapper', msg.from.toString() === 'admin' ? 'sent-wrapper' : 'received-wrapper']">
          <!-- Avatar for received messages (User) -->
          <img v-if="msg.from.toString() !== 'admin'" :src="selectedUser?.avatar || 'https://www.w3schools.com/howto/img_avatar.png'" class="msg-avatar" :title="selectedUser?.name" />

          <div class="message-container-inner" @mouseenter="hoveredMsg = msg.id" @mouseleave="hoveredMsg = null">
            <!-- Replied context -->
            <div v-if="msg.replyToId" class="reply-context">
               <i class="pi pi-reply"></i> {{ msg.replyContent || 'Tin nhắn gốc' }}
            </div>
            
            <div :class="['message', msg.from.toString() === 'admin' ? 'sent' : 'received', msg.isDeleted ? 'deleted' : '']">
              <div class="message-content">
                {{ msg.isDeleted ? 'Tin nhắn đã được thu hồi' : msg.message }}
              </div>

              <!-- Action Menu -->
              <div v-if="hoveredMsg === msg.id && !msg.isDeleted" class="message-actions-container">
                 <div class="message-actions shadow-sm">
                    <i class="pi pi-reply" title="Trả lời" @click="startReply(msg)"></i>
                    <i class="pi pi-face-smile" title="Thả cảm xúc" @click="toggleReactions(msg.id)"></i>
                    <i v-if="msg.from.toString() === 'admin'" class="pi pi-trash" title="Thu hồi" @click="recallMessage(msg.id)"></i>
                 </div>

                 <!-- Reaction Picker -->
                 <div v-if="reactionTargetId === msg.id" class="mini-reaction-picker shadow">
                   <span v-for="e in commonEmojis" :key="e" @click="reactToMessage(msg.id, e)">{{ e }}</span>
                 </div>
              </div>

              <!-- Reactions List -->
              <div v-if="msg.reactions && !msg.isDeleted" class="reactions-list" @dblclick="removeReaction(msg.id)" title="Nhấp đúp để gỡ cảm xúc" style="cursor: pointer;">
                {{ msg.reactions }}
              </div>
            </div>
            <!-- Message Timestamp -->
            <div class="message-time" :class="msg.from.toString() === 'admin' ? 'time-sent' : 'time-received'">
              {{ formatChatTime(msg.timestamp) }}
            </div>
          </div>

          <!-- Avatar for sent messages (Admin) -->
          <img v-if="msg.from.toString() === 'admin'" src="https://www.w3schools.com/howto/img_avatar.png" class="msg-avatar" title="Admin" />
        </div>
      </div>

      <!-- Typing indicator (Đưa ra ngoài vùng cuộn) -->
      <div v-if="isTypingRemote" :class="['typing-indicator-absolute', replyingTo ? 'with-reply' : '']">
           <span class="typing-dots">Đang soạn tin nhắn</span>
      </div>
      
      <!-- Reply Preview -->
      <div v-if="replyingTo" class="reply-preview-bar">
        <div class="reply-info">
          <i class="pi pi-reply"></i> <span>Đang trả lời: {{ replyingTo.message }}</span>
        </div>
        <i class="pi pi-times" @click="replyingTo = null"></i>
      </div>

      <div class="chat-input-area">
        <div class="emoji-picker-container">
           <i class="pi pi-face-smile" @click="showEmojiPicker = !showEmojiPicker"></i>
           <div v-if="showEmojiPicker" class="emoji-picker-panel shadow">
             <span v-for="e in chatEmojis" :key="e" @click="addEmoji(e)">{{ e }}</span>
           </div>
        </div>
        <input 
          v-model="newMessage" 
          type="text" 
          placeholder="Nhập tin nhắn..." 
          @keyup.enter="sendMessage"
          :disabled="!selectedUserId"
        />
        <div class="input-actions">
          <button @click="sendMessage" :disabled="!newMessage.trim() || !selectedUserId">
            <i class="pi pi-send"></i>
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, nextTick, computed, watch } from 'vue';
import { io } from 'socket.io-client';
import { state } from '../app/MyApp';

const props = defineProps(['initialUserId']);
const emit = defineEmits(['close']);

const isOpen = ref(false);
const unreadPerUser = ref({});
const totalUnread = computed(() => {
    return Object.values(unreadPerUser.value).reduce((a, b) => a + b, 0);
});

const selectedUserId = ref(props.initialUserId || '');
const newMessage = ref('');
const allMessages = ref([]);
const onlineUsers = ref([]);
const messageContainer = ref(null);
const socket = ref(null);
const isTypingRemote = ref(false);
const hoveredMsg = ref(null);
const replyingTo = ref(null);
const showEmojiPicker = ref(false);
const reactionTargetId = ref(null);
const showMenu = ref(false);
const getClearTimestamp = (userId) => {
  return localStorage.getItem('admin_clear_timestamp_' + userId) || 0;
};

const formatChatTime = (timestamp) => {
  if (!timestamp) return '';
  const date = new Date(timestamp);
  return date.getHours().toString().padStart(2, '0') + ':' + 
         date.getMinutes().toString().padStart(2, '0');
};

const clearLocalMessages = () => {
  if (!selectedUserId.value) return;
  const now = new Date().getTime();
  const userId = selectedUserId.value.toString();
  localStorage.setItem('admin_clear_timestamp_' + userId, now);
  allMessages.value = [];
  showMenu.value = false;
};

const reloadHistory = () => {
  if (!selectedUserId.value) return;
  localStorage.removeItem('admin_clear_timestamp_' + selectedUserId.value.toString());
  handleUserChange();
  showMenu.value = false;
};

const commonEmojis = ['❤️', '👍', '😂', '😮', '😢', '😡'];
const chatEmojis = ['😊', '😂', '😍', '😭', '😡', '👍', '🙏', '❤️', '😇', '😘', '😥', '🎉', '🔥', '✨', '👌', '👏'];

let typingTimeout = null;
let remoteTypingTimeout = null;

const toggleChat = () => {
    isOpen.value = !isOpen.value;
    if (isOpen.value && selectedUserId.value) {
        const selId = selectedUserId.value.toString();
        unreadPerUser.value[selId] = 0;
        // Đánh dấu đã đọc trong global state thay vì xóa
        const notif = state.chatNotifications.find(n => n.userId.toString() === selId);
        if (notif) notif.isRead = true;
        scrollToBottom();
    }
    // Reset global state if closing so clicking the same user again triggers the watch
    if (!isOpen.value) {
        state.selectedChatUserId = null;
    }
};

const selectedUser = computed(() => {
  return onlineUsers.value.find(u => u.id === selectedUserId.value);
});

const filteredMessages = computed(() => {
  if (!selectedUserId.value) return [];
  const selId = selectedUserId.value.toString();
  const clearTs = getClearTimestamp(selId);
  return allMessages.value.filter(m => {
    const isRelated = (m.from.toString() === 'admin' && m.to.toString() === selId) || 
                      (m.from.toString() === selId && m.to.toString() === 'admin');
    return isRelated && m.timestamp > clearTs;
  });
});

const handleUserChange = () => {
  if (selectedUserId.value) {
    const selId = selectedUserId.value.toString();
    // Đánh dấu đã đọc thay vì filter xóa
    const notif = state.chatNotifications.find(n => n.userId.toString() === selId);
    if (notif) notif.isRead = true;
    unreadPerUser.value[selId] = 0;

    socket.value.emit('get_history', {
      user1: 'admin',
      user2: selId
    });
  }
  scrollToBottom();
};

const scrollToBottom = async () => {
  await nextTick();
  if (messageContainer.value) {
    messageContainer.value.scrollTop = messageContainer.value.scrollHeight;
  }
};

const sendMessage = () => {
  if (!newMessage.value.trim() || !selectedUserId.value) return;

  const msgData = {
    from: 'admin',
    to: selectedUserId.value.toString(),
    message: newMessage.value,
    replyToId: replyingTo.value ? replyingTo.value.id : null,
    timestamp: new Date().getTime()
  };

  socket.value.emit('send_message', msgData);
  newMessage.value = '';
  replyingTo.value = null;
  showEmojiPicker.value = false;
  scrollToBottom();
};

const startReply = (msg) => {
  replyingTo.value = msg;
};

const toggleReactions = (msgId) => {
  reactionTargetId.value = reactionTargetId.value === msgId ? null : msgId;
};

const reactToMessage = (messageId, emoji) => {
  socket.value.emit('react_message', { messageId, reactions: emoji });
  reactionTargetId.value = null;
};

const removeReaction = (messageId) => {
  socket.value.emit('react_message', { messageId, reactions: null });
};

const recallMessage = (messageId) => {
  socket.value.emit('recall_message', { messageId });
};

const addEmoji = (emoji) => {
  newMessage.value += emoji;
};

onMounted(() => {
  const socketUrl = import.meta.env.VITE_SOCKET_URL || 'http://localhost:9092';
  socket.value = io(socketUrl);

  socket.value.on('connect', () => {
    socket.value.emit('login', {
      id: 'admin',
      name: state.user?.nameUser || 'Admin',
      role: 'admin'
    });
    
    // If initial user is provided, get history
    if (selectedUserId.value) {
        handleUserChange();
    }
  });

  socket.value.on('update_user_list', (users) => {
    onlineUsers.value = users.filter(u => u.role !== 'admin');
  });

  socket.value.on('receive_message', (data) => {
    allMessages.value.push(data);
    
    const fromId = data.from.toString();
    if (fromId !== 'admin') {
        const isCurrentlyChatting = isOpen.value && selectedUserId.value && selectedUserId.value.toString() === fromId;
        
        if (!isCurrentlyChatting) {
            unreadPerUser.value[fromId] = (unreadPerUser.value[fromId] || 0) + 1;
            
            // Cập nhật thông báo toàn cục cho Header
            const user = onlineUsers.value.find(u => u.id.toString() === fromId);
            const existingIdx = state.chatNotifications.findIndex(n => n.userId.toString() === fromId);
            
            const notif = {
                userId: fromId,
                name: user ? user.name : (data.name || 'Khách hàng'),
                avatar: user ? user.avatar : (data.avatar || 'https://www.w3schools.com/howto/img_avatar.png'),
                lastMessage: data.message,
                timestamp: data.timestamp || new Date().getTime(),
                count: (existingIdx >= 0 ? state.chatNotifications[existingIdx].count : 0) + 1,
                isRead: false
            };

            if (existingIdx >= 0) {
                state.chatNotifications.splice(existingIdx, 1);
            }
            state.chatNotifications.unshift(notif);
        }
    }
    
    scrollToBottom();
  });

  socket.value.on('history_response', (history) => {
    const formattedHistory = history.map(m => ({
        id: m.id,
        from: m.from,
        to: m.to,
        message: m.message,
        replyToId: m.replyToId,
        replyContent: m.replyContent,
        reactions: m.reactions,
        isDeleted: m.isDeleted,
        timestamp: m.timestamp
    }));
    allMessages.value = formattedHistory; 
    scrollToBottom();
  });

  socket.value.on('message_updated', (updatedMsg) => {
    const idx = allMessages.value.findIndex(m => m.id === updatedMsg.id);
    if (idx !== -1) {
        allMessages.value[idx].reactions = updatedMsg.reactions;
        allMessages.value[idx].isDeleted = updatedMsg.isDeleted;
        if (updatedMsg.isDeleted) {
            allMessages.value[idx].message = "Tin nhắn đã được thu hồi";
        }
    }
  });

  socket.value.on('typing', (data) => {
    if (selectedUserId.value && data.from.toString() === selectedUserId.value.toString()) {
        isTypingRemote.value = data.isTyping;
        scrollToBottom();
        
        if (remoteTypingTimeout) clearTimeout(remoteTypingTimeout);
        if (data.isTyping) {
            remoteTypingTimeout = setTimeout(() => {
                isTypingRemote.value = false;
            }, 5000);
        }
    }
  });
});

onUnmounted(() => {
  if (socket.value) {
    socket.value.disconnect();
  }
});

watch(filteredMessages, () => {
  scrollToBottom();
}, { deep: true });

watch(() => props.initialUserId, (newId) => {
  if (newId) {
    selectedUserId.value = newId;
    isOpen.value = true;
    handleUserChange();
  }
});

watch(newMessage, (val) => {
    if (socket.value && socket.value.connected && selectedUserId.value) {
        socket.value.emit('typing', {
            from: 'admin',
            to: selectedUserId.value.toString(),
            isTyping: val.length > 0
        });

        if (typingTimeout) clearTimeout(typingTimeout);
        if (val.length > 0) {
            typingTimeout = setTimeout(() => {
                socket.value.emit('typing', {
                    from: 'admin',
                    to: selectedUserId.value.toString(),
                    isTyping: false
                });
            }, 3000);
        }
    }
});
</script>

<style scoped>
.admin-chat-container {
  position: fixed;
  bottom: 20px;
  right: 20px;
  z-index: 9999;
}

.chat-toggle-btn {
  width: 60px;
  height: 60px;
  background-color: #f1b42f;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: white;
  font-size: 24px;
  cursor: pointer;
  position: relative;
  transition: transform 0.3s;
}

.chat-toggle-btn:hover {
  transform: scale(1.1);
}

.badge-count {
  position: absolute;
  top: -5px;
  right: -5px;
  background-color: #ff4757;
  color: white;
  font-size: 12px;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: bold;
  border: 2px solid white;
}

.admin-chat-widget {
  width: 350px;
  height: 500px;
  background: white;
  border-radius: 15px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  box-shadow: 0 10px 25px rgba(0,0,0,0.1);
}

.chat-header {
  background: #f1b42f;
  padding: 15px;
  color: white;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.header-info {
  display: flex;
  align-items: center;
  gap: 10px;
}

.avatar {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  border: 2px solid white;
}

.status-info {
  display: flex;
  flex-direction: column;
}

.name {
  font-weight: bold;
  font-size: 14px;
}

.status {
  font-size: 11px;
  opacity: 0.9;
  display: flex;
  align-items: center;
  gap: 4px;
}

.online-icon {
  font-size: 8px;
  color: #4cd137;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.dropdown-menu-container {
  position: relative;
}

.custom-dropdown {
  position: absolute;
  top: 25px;
  right: 0;
  background: white;
  border-radius: 8px;
  min-width: 150px;
  z-index: 1000;
  border: 1px solid #eee;
  overflow: hidden;
  box-shadow: 0 4px 12px rgba(0,0,0,0.1);
}

.dropdown-item {
  padding: 10px 15px;
  color: #333;
  font-size: 13px;
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  transition: background 0.2s;
}

.dropdown-item:hover {
  background: #f8f9fa;
  color: #f1b42f;
}

.dropdown-item i {
  font-size: 12px;
}

.user-selector {
  border-bottom: 1px solid #eee;
}

.chat-messages {
  flex: 1;
  padding: 20px;
  overflow-y: auto;
  background-color: #f8f9fa;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.no-chat {
  text-align: center;
  color: #888;
  font-size: 13px;
  margin-top: 50%;
}

.message {
  width: fit-content;
  max-width: 100%;
  padding: 10px 15px;
  border-radius: 15px;
  font-size: 14px;
  line-height: 1.4;
  word-break: break-word;
}

.sent {
  align-self: flex-end;
  background-color: #f1b42f;
  color: white;
  border-bottom-right-radius: 2px;
}

.received {
  align-self: flex-start;
  background-color: white;
  color: #333;
  border-bottom-left-radius: 2px;
  box-shadow: 0 2px 5px rgba(0,0,0,0.05);
}

.typing-indicator-absolute {
    position: absolute;
    bottom: 65px;
    left: 20px;
    font-style: italic;
    color: #888;
    font-size: 11px;
    z-index: 10;
    pointer-events: none;
    transition: bottom 0.3s;
}

.typing-indicator-absolute.with-reply {
    bottom: 100px; /* Nhích lên khi có thanh Reply */
}

.typing-dots::after {
  content: '...';
  display: inline-block;
  width: 12px;
  animation: typing-animation 1.5s infinite;
}

@keyframes typing-animation {
  0% { content: ''; }
  33% { content: '.'; }
  66% { content: '..'; }
  100% { content: '...'; }
}

/* === Message Layout === */
.message-wrapper {
  margin-bottom: 18px;
  display: flex;
  align-items: flex-end;
  gap: 8px;
}

.sent-wrapper { 
  flex-direction: row; 
  justify-content: flex-end; 
}
.received-wrapper { 
  flex-direction: row; 
  justify-content: flex-start;
}

.msg-avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #eee;
  flex-shrink: 0;
}

.message-container-inner {
  position: relative;
  max-width: 75%;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.message-time {
  font-size: 10px;
  color: #999;
  margin-top: 2px;
  padding: 0 5px;
}
.sent-wrapper .message-time { text-align: right; }
.received-wrapper .message-time { text-align: left; }

.sent-wrapper .message-container-inner { align-items: flex-end; }
.received-wrapper .message-container-inner { align-items: flex-start; }

/* === Reply context === */
.reply-context {
  font-size: 11px;
  color: #777;
  padding: 3px 8px;
  background: rgba(0,0,0,0.07);
  border-left: 3px solid #f1b42f;
  border-radius: 6px;
  max-width: 200px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* === Message Bubble === */
.message {
  position: relative;
  width: fit-content;
  max-width: 100%;
  padding: 9px 14px;
  border-radius: 16px;
  font-size: 14px;
  line-height: 1.5;
  word-break: break-word;
}

.sent {
  background-color: #f1b42f;
  color: white;
  border-bottom-right-radius: 4px;
  cursor: pointer; /* Cho phép hover tốt hơn */
}

.received {
  background-color: white;
  color: #333;
  border-bottom-left-radius: 4px;
  box-shadow: 0 1px 4px rgba(0,0,0,0.08);
}

.deleted {
  background-color: #f0f0f0 !important;
  color: #aaa !important;
  border: 1px dashed #ccc !important;
}

.deleted .message-content {
  font-style: italic;
  font-size: 13px;
}

/* === Reactions display === */
.reactions-list {
  font-size: 15px;
  margin-top: 2px;
  padding: 1px 5px;
  background: white;
  border-radius: 12px;
  box-shadow: 0 1px 4px rgba(0,0,0,0.1);
  display: inline-block;
}

.message-actions-container {
  position: absolute;
  top: -38px; /* Đẩy sát xuống một chút */
  right: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  z-index: 10000;
  padding-bottom: 10px; /* Tạo vùng đệm để không bị mất hover khi di chuyển chuột lên */
  pointer-events: auto;
}

.message-actions {
  background: white;
  border-radius: 20px;
  padding: 6px 14px;
  display: flex;
  gap: 15px;
  border: 1px solid #ddd;
  box-shadow: 0 4px 12px rgba(0,0,0,0.18);
  pointer-events: auto; /* Quan trọng: đảm bảo click được */
}

.message-actions i {
  font-size: 16px;
  color: #555;
  cursor: pointer;
  transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1);
  display: flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  border-radius: 50%;
}

.message-actions i:hover {
  color: #f1b42f;
  background-color: #fff8e8;
  transform: scale(1.15);
}

.received-wrapper .message-actions-container {
  left: 0;
  right: auto;
  align-items: flex-start;
}
.action-btn.danger:hover { background: #fde8e8; color: #e53e3e; }

.mini-reaction-picker {
  background: white;
  border-radius: 25px;
  padding: 5px 12px;
  display: flex;
  gap: 8px;
  margin-top: 5px;
  font-size: 20px;
}

.mini-reaction-picker span {
  font-size: 18px;
  cursor: pointer;
  transition: transform 0.15s;
  display: inline-block;
}

.mini-reaction-picker span:hover { transform: scale(1.4); }

/* === Typing indicator === */
.typing-indicator-absolute {
  position: absolute;
  bottom: 65px;
  left: 20px;
  font-style: italic;
  color: #888;
  font-size: 11px;
  z-index: 10;
  pointer-events: none;
  transition: bottom 0.3s;
}

.typing-indicator-absolute.with-reply { bottom: 100px; }
.admin-chat-widget { position: relative; }

.typing-dots::after {
  content: '...';
  display: inline-block;
  width: 12px;
  animation: typing-animation 1.5s infinite;
}

@keyframes typing-animation {
  0% { content: ''; }
  33% { content: '.'; }
  66% { content: '..'; }
  100% { content: '...'; }
}

/* === Reply Preview Bar === */
.reply-preview-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: #fff8e8;
  border-top: 1px solid #f1b42f44;
  padding: 7px 14px;
  font-size: 12px;
  color: #666;
}

.reply-info { display: flex; align-items: center; gap: 6px; overflow: hidden; }
.reply-info span { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }

/* === Emoji Picker (input area) === */
.emoji-picker-container { position: relative; }
.emoji-picker-container i { font-size: 20px; color: #888; cursor: pointer; }

.emoji-picker-panel {
  position: absolute;
  bottom: 42px;
  left: 0;
  background: white;
  border-radius: 12px;
  padding: 10px;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 6px;
  width: 160px;
  font-size: 18px;
  z-index: 30;
  box-shadow: 0 4px 20px rgba(0,0,0,0.15);
}

.emoji-picker-panel span { cursor: pointer; text-align: center; transition: transform 0.15s; }
.emoji-picker-panel span:hover { transform: scale(1.25); }

/* === Input Area === */
.chat-input-area {
  padding: 10px 14px;
  border-top: 1px solid #eee;
  display: flex;
  align-items: center;
  gap: 8px;
}

.chat-input-area input {
  flex: 1;
  border: 1px solid #ddd;
  border-radius: 20px;
  padding: 8px 14px;
  outline: none;
  font-size: 14px;
  background: #f8f9fa;
}

.input-actions button {
  background: #f1b42f;
  border: none;
  color: white;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  flex-shrink: 0;
}

.input-actions button:disabled { background: #ddd; }
</style>

