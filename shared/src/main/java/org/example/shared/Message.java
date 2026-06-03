package org.example.shared;

import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import java.io.StringReader;


public class Message {
    private int id;
    private String from;
    private String to;
    private String text;
    private String type;
    private String password;
    private String time;
    private String status;

    public Message() {
        this.id = 0;
        this.status = "sent";
    }

    // Конструктор для відправки повідомлень з клієнта
    public Message(String from, String to, String text, String type) {
        this.id = 0;
        this.from = from;
        this.to = to;
        this.text = text;
        this.type = type;
        this.password = "";
        this.time = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
        this.status = "sent";
    }

    // Конструктор для авторизації/реєстрації
    public Message(String from, String to, String text, String type, String password) {
        this.id = 0;
        this.from = from;
        this.to = to;
        this.text = text;
        this.type = type;
        this.password = password;
        this.time = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
        this.status = "sent";
    }

    // Конструктор для сервера (коли все дістаємо з бази даних SQLite)
    public Message(int id, String from, String to, String text, String type, String password, String time, String status) {
        this.id = id;
        this.from = from;
        this.to = to;
        this.text = text;
        this.type = type;
        this.password = password;
        this.time = time;
        this.status = status;
    }

    private String escapeXml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    public String toXml() {
        StringBuilder sb = new StringBuilder();
        sb.append("<message id=\"").append(id).append("\" ")
                .append("type=\"").append(escapeXml(type)).append("\" ")
                .append("sender=\"").append(escapeXml(from)).append("\" ")
                .append("receiver=\"").append(escapeXml(to)).append("\" ")
                .append("pass=\"").append(escapeXml(password)).append("\" ")
                .append("time=\"").append(escapeXml(time)).append("\" ")
                .append("status=\"").append(escapeXml(status)).append("\">");
        sb.append("<content>").append(text != null ? escapeXml(text) : "").append("</content>");
        sb.append("</message>");
        return sb.toString();
    }

    public static Message fromXml(String xml) {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            SAXParser parser = factory.newSAXParser();
            MessageParserHandler handler = new MessageParserHandler();
            parser.parse(new InputSource(new StringReader(xml)), handler);
            return handler.getMessage();
        } catch (Exception e) {
            return new Message("Unknown", "all", "", "message");
        }
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getFrom() { return from; }
    public void setFrom(String from) { this.from = from; }
    public String getTo() { return to; }
    public void setTo(String to) { this.to = to; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    private static class MessageParserHandler extends DefaultHandler {
        private Message message = new Message();
        private StringBuilder elementValue = new StringBuilder();

        public Message getMessage() { return message; }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attributes) throws SAXException {
            elementValue.setLength(0);
            if (qName.equalsIgnoreCase("message")) {
                String idVal = attributes.getValue("id");
                if (idVal != null) message.setId(Integer.parseInt(idVal));
                message.setType(attributes.getValue("type"));
                message.setFrom(attributes.getValue("sender"));
                message.setTo(attributes.getValue("receiver"));
                message.setPassword(attributes.getValue("pass") != null ? attributes.getValue("pass") : "");
                message.setTime(attributes.getValue("time") != null ? attributes.getValue("time") : "");
                message.setStatus(attributes.getValue("status") != null ? attributes.getValue("status") : "sent");
            }
        }

        @Override
        public void characters(char[] ch, int start, int length) throws SAXException {
            elementValue.append(ch, start, length);
        }

        @Override
        public void endElement(String uri, String localName, String qName) throws SAXException {
            if (qName.equalsIgnoreCase("content")) {
                message.setText(elementValue.toString().trim());
            }
        }
    }
}

