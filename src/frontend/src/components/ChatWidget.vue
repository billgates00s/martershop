<template>
  <div v-if="state.isAuthenticated" class="chat-widget">
    <div v-if="!isOpen" class="chat-button shadow-lg" @click="toggleChat">
      <i class="pi pi-comments"></i>
      <span v-if="unreadCount > 0" class="badge-count">{{ unreadCount }}</span>
    </div>
    
    <div v-else class="chat-window shadow-lg">
      <div class="chat-header">
        <div class="header-info" @click.stop>
          <img src="https://www.w3schools.com/howto/img_avatar.png" alt="Admin" class="avatar" />
          <div class="status-info">
            <span class="name">Hỗ trợ khách hàng</span>
            <span class="status"><i class="pi pi-circle-fill online-icon"></i> Trực tuyến</span>
          </div>
        </div>
        <div class="header-actions">
          <div class="dropdown-menu-container" @click.stop>
            <i class="pi pi-ellipsis-v" @click.stop="showMenu = !showMenu"></i>
            <div v-if="showMenu" class="custom-dropdown shadow" @click.stop>
               <div class="dropdown-item" @click="clearLocalMessages">
                  <i class="pi pi-trash"></i> Xóa tin nhắn
               </div>
            </div>
          </div>
          <i class="pi pi-minus" @click="toggleChat"></i>
        </div>
      </div>
      
      <div class="chat-messages" ref="messageContainer">
        <div v-if="messages.length === 0" class="welcome-msg">
          👋 Xin chào! Chúng tôi có thể giúp gì cho bạn?
        </div>
        <div v-for="(msg, index) in messages" :key="index" :class="['message-wrapper', msg.from.toString() === (state.user?.id || '').toString() ? 'sent-wrapper' : 'received-wrapper']">
          <!-- Avatar for received messages (Admin) -->
          <img v-if="msg.from.toString() !== (state.user?.id || '').toString()" src="https://www.w3schools.com/howto/img_avatar.png" class="msg-avatar" title="Admin" />
          
          <div class="message-container-inner" @mouseenter="hoveredMsg = msg.id" @mouseleave="hoveredMsg = null">
            <!-- Replied context -->
            <div v-if="msg.replyToId" class="reply-context">
               <i class="pi pi-reply"></i> {{ msg.replyContent || 'Đang trả lời...' }}
            </div>
            
            <div :class="['message', msg.from.toString() === (state.user?.id || '').toString() ? 'sent' : 'received', msg.isDeleted ? 'deleted' : '']" style="cursor: pointer;">
              <div class="message-content">
                {{ msg.isDeleted ? 'Tin nhắn đã được thu hồi' : msg.message }}
              </div>
              
              <!-- Action Menu (Chỉnh vị trí để không bị lệch) -->
              <div v-if="hoveredMsg === msg.id && !msg.isDeleted" class="message-actions-container">
                 <div class="message-actions shadow-sm">
                    <i class="pi pi-reply" title="Trả lời" @click="startReply(msg)"></i>
                    <i class="pi pi-face-smile" title="Thả cảm xúc" @click="toggleReactions(msg.id)"></i>
                    <i v-if="msg.from.toString() === (state.user?.id || '').toString()" class="pi pi-trash" title="Thu hồi" @click="recallMessage(msg.id)"></i>
                 </div>

                 <!-- Reaction Picker (Nằm gọn bên trong) -->
                 <div v-if="reactionTargetId === msg.id" class="mini-reaction-picker shadow">
                   <span v-for="e in commonEmojis" :key="e" @click="reactToMessage(msg.id, e)">{{ e }}</span>
                 </div>
              </div>

              <!-- Reactions Display -->
              <div v-if="msg.reactions && !msg.isDeleted" class="reactions-list" @dblclick="removeReaction(msg.id)" title="Nhấp đúp để gỡ cảm xúc" style="cursor: pointer;">
                {{ msg.reactions }}
              </div>
            </div>
            <!-- Message Timestamp -->
            <div class="message-time" :class="msg.from.toString() === (state.user?.id || '').toString() ? 'time-sent' : 'time-received'">
              {{ formatChatTime(msg.timestamp) }}
            </div>
          </div>

          <!-- Avatar for sent messages (User) -->
          <img v-if="msg.from.toString() === (state.user?.id || '').toString()" :src="state.user?.avatar || 'https://www.w3schools.com/howto/img_avatar.png'" class="msg-avatar" title="Bạn" />
        </div>
      </div>

      <!-- Typing indicator (đưa ra ngoài vùng cuộn) -->
      <div v-if="isTypingRemote" :class="['typing-indicator-absolute', replyingTo ? 'with-reply' : '']">
         <span class="typing-dots">Đang soạn tin nhắn</span>
      </div>
      
      <!-- Reply Preview Bar -->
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
        />
        <div class="input-actions">
          <button @click="sendMessage" :disabled="!newMessage.trim()">
            <i class="pi pi-send"></i>
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, nextTick, watch } from 'vue';
import { io } from 'socket.io-client';
import { state } from '../app/MyApp';

const isOpen = ref(false);
const unreadCount = ref(0);
const newMessage = ref('');
const messages = ref([]);
const messageContainer = ref(null);
const socket = ref(null);
const isTypingRemote = ref(false);
const hoveredMsg = ref(null);
const replyingTo = ref(null);
const showEmojiPicker = ref(false);
const reactionTargetId = ref(null);
const showMenu = ref(false);
const lastClearTimestamp = ref(localStorage.getItem('chat_clear_timestamp') || 0);

const clearLocalMessages = () => {
  const now = new Date().getTime();
  lastClearTimestamp.value = now;
  localStorage.setItem('chat_clear_timestamp', now);
  messages.value = [];
  showMenu.value = false;
};

const formatChatTime = (timestamp) => {
  if (!timestamp) return '';
  const date = new Date(timestamp);
  return date.getHours().toString().padStart(2, '0') + ':' + 
         date.getMinutes().toString().padStart(2, '0');
};

const commonEmojis = ['❤️', '👍', '😂', '😮', '😢', '😡'];
const chatEmojis = ['😊', '😂', '😍', '😭', '😡', '👍', '🙏', '❤️', '😇', '😘', '😥', '🎉', '🔥', '✨', '👌', '👏'];

let typingTimeout = null;
let remoteTypingTimeout = null;
const loginToSocket = () => {
    if (state.isAuthenticated && state.user && socket.value && socket.value.connected) {
        socket.value.emit('login', {
            id: state.user.id.toString(),
            name: state.user.nameUser,
            email: state.user.email,
            phone: state.user.phone,
            avatar: state.user.avatar,
            address: state.user.address,
            createdAt: state.user.createdAt,
            role: state.user.userType?.name || 'user'
        });
        
        // Also request history
        socket.value.emit('get_history', {
            user1: state.user.id.toString(),
            user2: 'admin'
        });
    }
};

const toggleChat = () => {
  isOpen.value = !isOpen.value;
  if (isOpen.value) {
    unreadCount.value = 0;
    scrollToBottom();
  }
};

const scrollToBottom = async () => {
  await nextTick();
  if (messageContainer.value) {
    messageContainer.value.scrollTop = messageContainer.value.scrollHeight;
  }
};

const sendMessage = () => {
  if (!newMessage.value.trim()) return;

  const msgData = {
    from: (state.user?.id || 'guest-' + Math.random().toString(36).substr(2, 9)).toString(),
    to: 'admin',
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

const initSocket = () => {
    if (!socket.value) {
        const socketUrl = import.meta.env.VITE_SOCKET_URL || 'http://localhost:9092';
        socket.value = io(socketUrl);
        
        socket.value.on('connect', () => {
            loginToSocket();
        });

        socket.value.on('receive_message', (data) => {
            if (data.timestamp > lastClearTimestamp.value) {
                messages.value.push(data);
            }
            if (!isOpen.value && data.from.toString() === 'admin') {
                unreadCount.value++;
            }
            scrollToBottom();
        });

        socket.value.on('history_response', (history) => {
            messages.value = history
              .filter(m => m.timestamp > lastClearTimestamp.value)
              .map(m => ({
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
            scrollToBottom();
        });

        socket.value.on('message_updated', (updatedMsg) => {
            const idx = messages.value.findIndex(m => m.id === updatedMsg.id);
            if (idx !== -1) {
                messages.value[idx].reactions = updatedMsg.reactions;
                messages.value[idx].isDeleted = updatedMsg.isDeleted;
                if (updatedMsg.isDeleted) {
                    messages.value[idx].message = "Tin nhắn đã được thu hồi";
                }
            }
        });

        socket.value.on('typing', (data) => {
            if (data.from.toString() === 'admin') {
                isTypingRemote.value = data.isTyping;
                scrollToBottom();
                
                // Safety timeout to hide indicator if stop event is missed
                if (remoteTypingTimeout) clearTimeout(remoteTypingTimeout);
                if (data.isTyping) {
                    remoteTypingTimeout = setTimeout(() => {
                        isTypingRemote.value = false;
                    }, 5000);
                }
            }
        });
    } else if (!socket.value.connected) {
        socket.value.connect();
    }
};

onMounted(() => {
    if (state.isAuthenticated) {
        initSocket();
    }
});

watch([() => state.user, () => state.isAuthenticated], ([user, auth]) => {
    if (auth && user) {
        initSocket();
        loginToSocket();
    } else if (!auth) {
        if (socket.value) {
            socket.value.disconnect();
        }
    }
}, { immediate: true });

onUnmounted(() => {
  if (socket.value) {
    socket.value.disconnect();
  }
});

watch(messages, () => {
  scrollToBottom();
}, { deep: true });

watch(newMessage, (val) => {
    if (socket.value && socket.value.connected && state.user) {
        // Emit typing: true
        socket.value.emit('typing', {
            from: state.user.id.toString(),
            to: 'admin',
            isTyping: val.length > 0
        });

        // Debounce typing: false
        if (typingTimeout) clearTimeout(typingTimeout);
        if (val.length > 0) {
            typingTimeout = setTimeout(() => {
                socket.value.emit('typing', {
                    from: state.user.id.toString(),
                    to: 'admin',
                    isTyping: false
                });
            }, 3000);
        }
    }
});
</script>

<style scoped>
.chat-widget {
  position: fixed;
  bottom: 100px;
  right: 24px;
  z-index: 9999;
  font-family: 'Inter', sans-serif;
}

.chat-button {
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
  box-shadow: 0 4px 12px rgba(0,0,0,0.15);
  transition: transform 0.3s;
  position: relative;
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

.chat-button:hover {
  transform: scale(1.1);
}

.chat-window {
  width: 350px;
  height: 500px;
  background: white;
  border-radius: 15px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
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
  min-width: 130px;
  z-index: 1000;
  border: 1px solid #eee;
  overflow: hidden;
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

.chat-messages {
  flex: 1;
  padding: 20px;
  overflow-y: auto;
  background-color: #f8f9fa;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.welcome-msg {
  text-align: center;
  color: #888;
  font-size: 13px;
  margin-bottom: 20px;
}

.message-container-inner {
  position: relative;
  max-width: 80%;
  display: flex;
  flex-direction: column;
}

.sent-wrapper .message-container-inner {
  align-items: flex-end; /* Ép tin nhắn sent sát lề phải (gần avatar) */
}

.received-wrapper .message-container-inner {
  align-items: flex-start; /* Ép tin nhắn received sát lề trái (gần avatar) */
}

.message-time {
  font-size: 10px;
  color: #9ea8b5;
  margin-top: 2px;
  padding: 0 4px;
}
.sent-wrapper .message-time { text-align: right; }
.received-wrapper .message-time { text-align: left; }

.message {
  width: fit-content; /* Quan trọng: để bong bóng co lại theo nội dung */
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
    bottom: 65px; /* Ngay trên ô nhập liệu */
    left: 20px;
    font-style: italic;
    color: #888;
    font-size: 11px;
    z-index: 10;
    pointer-events: none;
    transition: bottom 0.3s;
}

.typing-indicator-absolute.with-reply {
    bottom: 100px;
}

/* Đảm bảo khung chat có position relative */
.chat-window {
  position: relative;
}

.typing-dots::after {
  content: '...';
  display: inline-block;
  width: 12px;
  animation: typing-animation 1.5s infinite;
}

.message-wrapper {
  margin-bottom: 15px;
}

.sent-wrapper {
  display: flex;
  flex-direction: row;
  justify-content: flex-end;
  align-items: flex-end;
  gap: 8px;
}

.received-wrapper {
  display: flex;
  flex-direction: row;
  justify-content: flex-start;
  align-items: flex-end;
  gap: 8px;
}

.msg-avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid #eee;
}

.message-container-inner {
  position: relative;
  max-width: 85%;
}

.reply-context {
  font-size: 11px;
  color: #888;
  padding: 2px 8px;
  background: rgba(0,0,0,0.05);
  border-radius: 10px;
  margin-bottom: 2px;
  max-width: 200px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.message-actions-container {
  position: absolute;
  top: -38px;
  right: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  z-index: 10000;
  padding-bottom: 10px;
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
  pointer-events: auto;
}

.received-wrapper .message-actions-container {
  left: 0;
  right: auto;
  align-items: flex-start;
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
  cursor: pointer;
  transition: transform 0.2s;
}

.mini-reaction-picker span:hover {
  transform: scale(1.4);
}

.reactions-list {
  position: absolute;
  bottom: -12px;
  right: 5px;
  background: white;
  border-radius: 12px;
  padding: 2px 6px;
  font-size: 11px;
  box-shadow: 0 2px 4px rgba(0,0,0,0.1);
  border: 1px solid #eee;
}

.received-wrapper .reactions-list {
  left: 5px;
  right: auto;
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

.reply-preview-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: #f8f9fa;
  padding: 8px 15px;
  border-top: 1px solid #eee;
  font-size: 12px;
  color: #666;
}

.reply-info {
  display: flex;
  align-items: center;
  gap: 8px;
}

.emoji-picker-container {
  position: relative;
}

.emoji-picker-container i {
  font-size: 20px;
  color: #888;
  cursor: pointer;
}

.emoji-picker-panel {
  position: absolute;
  bottom: 40px;
  left: 0;
  background: white;
  border-radius: 10px;
  padding: 10px;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  width: 150px;
  font-size: 18px;
  z-index: 20;
}

.emoji-picker-panel span {
  cursor: pointer;
  text-align: center;
}

.emoji-picker-panel span:hover {
  transform: scale(1.2);
}

@keyframes typing-animation {
  0% { content: ''; }
  33% { content: '.'; }
  66% { content: '..'; }
  100% { content: '...'; }
}

.chat-input-area {
  padding: 15px;
  border-top: 1px solid #eee;
  display: flex;
  align-items: center;
  gap: 10px;
}

.chat-input-area input {
  flex: 1;
  border: 1px solid #ddd;
  border-radius: 20px;
  padding: 8px 15px;
  outline: none;
  font-size: 14px;
}

.input-actions button {
  background: #f1b42f;
  border: none;
  color: white;
  width: 35px;
  height: 35px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.input-actions button:disabled {
  background: #ccc;
}
</style>
