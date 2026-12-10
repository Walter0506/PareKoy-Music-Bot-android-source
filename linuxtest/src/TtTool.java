import com.parekoy.android.ServerProfile;
import com.parekoy.android.TtFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * 0.11 Linux test: runs the app's own .tt code (TtFile, the same class the phone uses).
 *   TtTool import <file.tt> <outPrefix> [existing.json...]  -> one saved-server JSON per new host
 *   TtTool export <out.tt> <profile.json...>                 -> a .tt file of those servers
 */
public class TtTool {
    public static void main(String[] a) throws Exception {
        if (a[0].equals("import")) {
            List<ServerProfile> existing = new ArrayList<>();
            for (int i = 3; i < a.length; i++) existing.add(load(a[i]));
            TtFile.Result r = TtFile.read(Files.readAllBytes(Paths.get(a[1])), existing);
            if (r.error != null) { System.out.println("ERROR: " + r.error); return; }
            System.out.println(r.added.size() + " server(s) imported from the .tt file.");
            for (String n : r.notes) System.out.println("NOTE: " + n);
            int i = 0;
            for (ServerProfile p : r.added) {
                String out = a[2] + (++i) + ".json";
                Files.write(Paths.get(out), p.toJson().toString(2).getBytes(StandardCharsets.UTF_8));
                System.out.println("SERVER " + i + " -> " + out + ": name=[" + p.name + "] host=[" + p.host + "] tcp=" + p.tcpPort
                        + " udp=" + p.udpPort + " enc=" + p.encrypted + " user=[" + p.username + "] pass=[" + p.password
                        + "] nick=[" + p.nickname + "] status=[" + p.status + "] channel=[" + p.channel + "] chpass=["
                        + p.channelPassword + "] gender=" + p.gender);
            }
        } else {
            List<ServerProfile> ps = new ArrayList<>();
            for (int i = 2; i < a.length; i++) ps.add(load(a[i]));
            String xml = TtFile.write(ps);
            Files.write(Paths.get(a[1]), xml.getBytes(StandardCharsets.UTF_8));
            System.out.print(xml);
        }
    }

    static ServerProfile load(String f) throws Exception {
        return ServerProfile.fromJson(new org.json.JSONObject(new String(Files.readAllBytes(Paths.get(f)), StandardCharsets.UTF_8)));
    }
}
