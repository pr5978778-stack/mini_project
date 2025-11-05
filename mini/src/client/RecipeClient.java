package client;

import java.io.*;
import java.net.Socket;

import net.Request;
import net.Response;

public class RecipeClient {
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;

    public RecipeClient(String host, int port) throws IOException {
        socket = new Socket(host, port);
        out = new ObjectOutputStream(socket.getOutputStream());
        in = new ObjectInputStream(socket.getInputStream());
    }

    public Response sendRequest(Request req) throws IOException, ClassNotFoundException {
        out.writeObject(req);
        out.flush();
        Object o = in.readObject();
        return (Response) o;
    }

    public void close() {
        try { socket.close(); } catch (IOException ignored) {}
    }
}
