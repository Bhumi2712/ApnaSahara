# Lightweight Nginx Web Server for ApnaSahara Web Demo
FROM nginx:alpine

COPY nginx.conf /etc/nginx/conf.d/default.conf

# Copy web demo static files to Nginx default html folder
COPY index.html /usr/share/nginx/html/index.html
COPY style.css /usr/share/nginx/html/style.css
COPY app.js /usr/share/nginx/html/app.js
COPY confirmation.js /usr/share/nginx/html/confirmation.js
COPY contact-matcher.js /usr/share/nginx/html/contact-matcher.js
COPY assistant-core.js /usr/share/nginx/html/assistant-core.js
COPY contact-store.js /usr/share/nginx/html/contact-store.js
COPY reminder-store.js /usr/share/nginx/html/reminder-store.js

# Expose port 80 inside container
EXPOSE 80

# Start Nginx server
CMD ["nginx", "-g", "daemon off;"]
