// The TeamTalk Android app's own .tt reader (Utils.getXmlServerEntries, copied verbatim from
// TeamTalk5 Client/TeamTalkAndroid), run on Linux on a file Parekoy exported.
import java.io.StringReader; import java.util.Vector;
import javax.xml.parsers.*; import org.w3c.dom.*; import org.xml.sax.InputSource;
public class TtAndroidRead {
  static class Log { static void e(String a, String b) { System.out.println("LOG " + b); } }
  static final String TAG = "tt";
  static class ServerEntry { enum ServerType { LOCAL, OFFICIAL, PUBLIC, UNOFFICIAL }
    String servername="", ipaddr="", username="", password="", nickname="", statusmsg="", channel="", chanpasswd="", cacert="", clientcert="", clientcertkey="", stats_motd="", stats_country="";
    int tcpport, udpport, stats_usercount; boolean encrypted, verifypeer, remember, rememberLastChannel; ServerType servertype = ServerType.LOCAL; }
    public static Vector<ServerEntry> getXmlServerEntries(String xml) {
        Vector<ServerEntry> servers = new Vector<>();
        DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
        DocumentBuilder dBuilder;
        Document doc;
        try {
            dBuilder = dbFactory.newDocumentBuilder();
            doc = dBuilder.parse(new InputSource(new StringReader(xml)));
        }
        catch(Exception e) {
            Log.e(TAG, "Failed to parse server entries");
            return servers;
        }
        
        doc.getDocumentElement().normalize();
        
        NodeList nList = doc.getElementsByTagName("host");
        for (int i = 0; i < nList.getLength(); i++) {
            Node hostnode = nList.item(i);
            if (hostnode.getNodeType() == Node.ELEMENT_NODE) {
                Element hostelement = (Element) hostnode;
                ServerEntry entry = new ServerEntry();
                NodeList namenode = hostelement.getElementsByTagName("name");
                if (namenode.getLength() > 0)
                    entry.servername = namenode.item(0).getTextContent();
                NodeList ipaddrnode = hostelement.getElementsByTagName("address");
                if (ipaddrnode.getLength() > 0)
                    entry.ipaddr = ipaddrnode.item(0).getTextContent();
                NodeList tcpportnode = hostelement.getElementsByTagName("tcpport");
                try {
                    if (tcpportnode.getLength() > 0)
                        entry.tcpport = Integer.parseInt(tcpportnode.item(0).getTextContent());
                    NodeList udpportnode = hostelement.getElementsByTagName("udpport");
                    if (udpportnode.getLength() > 0)
                        entry.udpport = Integer.parseInt(udpportnode.item(0).getTextContent());
                }
                catch(NumberFormatException e) {
                    continue;
                }
                NodeList listingnode = hostelement.getElementsByTagName("listing");
                if (listingnode.getLength() > 0) {
                    switch (listingnode.item(0).getTextContent()) {
                        case "official" :
                            entry.servertype = ServerEntry.ServerType.OFFICIAL;
                            break;
                        case "public" :
                            entry.servertype = ServerEntry.ServerType.PUBLIC;
                            break;
                        case "private" :
                            entry.servertype = ServerEntry.ServerType.UNOFFICIAL;
                            break;
                    }
                }
                NodeList encryptednode = hostelement.getElementsByTagName("encrypted");
                if (encryptednode.getLength() > 0)
                    entry.encrypted = encryptednode.item(0).getTextContent().equalsIgnoreCase("true");
                // process <trusted-certificate>
                NodeList certificatenode = hostelement.getElementsByTagName("trusted-certificate");
                if (certificatenode.getLength() > 0) {
                    Node trustednode = certificatenode.item(0);
                    if (trustednode.getNodeType() == Node.ELEMENT_NODE) {
                        Element trustedelement = (Element)trustednode;
                        NodeList cacertnode = trustedelement.getElementsByTagName("certificate-authority-pem");
                        if (cacertnode.getLength() > 0)
                            entry.cacert = cacertnode.item(0).getTextContent();
                        NodeList clientcertnode = trustedelement.getElementsByTagName("client-certificate-pem");
                        if (clientcertnode.getLength() > 0)
                            entry.clientcert = clientcertnode.item(0).getTextContent();
                        NodeList clientkeynode = trustedelement.getElementsByTagName("client-private-key-pem");
                        if (clientkeynode.getLength() > 0)
                            entry.clientcertkey = clientkeynode.item(0).getTextContent();
                        NodeList verifynode = trustedelement.getElementsByTagName("verify-peer");
                        if (verifynode.getLength() > 0)
                            entry.verifypeer = verifynode.item(0).getTextContent().equalsIgnoreCase("true");
                    }
                }
                //process <auth>
                NodeList authlist = hostelement.getElementsByTagName("auth");
                if (authlist.getLength() > 0) {
                    Node authnode = authlist.item(0);
                    if (authnode.getNodeType() == Node.ELEMENT_NODE) {
                        Element authelement = (Element) authnode;
                        NodeList usernamenode = authelement.getElementsByTagName("username");
                        if (usernamenode.getLength() > 0)
                            entry.username = usernamenode.item(0).getTextContent();
                        NodeList passwordnode = authelement.getElementsByTagName("password");
                        if (passwordnode.getLength() > 0)
                            entry.password = passwordnode.item(0).getTextContent();
                        NodeList nicknamenode = authelement.getElementsByTagName("nickname");
                        if (nicknamenode.getLength() > 0)
                            entry.nickname = nicknamenode.item(0).getTextContent();
                        NodeList statusmsgnode = authelement.getElementsByTagName("statusmsg");
                        if (statusmsgnode.getLength() > 0)
                            entry.statusmsg = statusmsgnode.item(0).getTextContent();
                    }
                }
                //process <join>
                NodeList joinlist = hostelement.getElementsByTagName("join");
                if (joinlist.getLength() > 0) {
                    Node joinnode = joinlist.item(0);
                    if (joinnode.getNodeType() == Node.ELEMENT_NODE) {
                        Element joinelement = (Element) joinnode;
                        NodeList joinlastchannelnode = hostelement.getElementsByTagName("join-last-channel");
                        if (joinlastchannelnode.getLength() > 0)
                            entry.rememberLastChannel = joinlastchannelnode.item(0).getTextContent().equalsIgnoreCase("true");
                        NodeList channelnode = joinelement.getElementsByTagName("channel");
                        if (channelnode.getLength() > 0)
                            entry.channel = channelnode.item(0).getTextContent();
                        NodeList passwordnode = joinelement.getElementsByTagName("password");
                        if (passwordnode.getLength() > 0)
                            entry.chanpasswd = passwordnode.item(0).getTextContent();
                    }
                }
                //process <stats>
                NodeList statslist = hostelement.getElementsByTagName("stats");
                if (statslist.getLength() > 0) {
                    Node statsnode = statslist.item(0);
                    if (statsnode.getNodeType() == Node.ELEMENT_NODE) {
                        Element statselement = (Element) statsnode;
                        NodeList mothnode = statselement.getElementsByTagName("motd");
                        if (mothnode.getLength() > 0) {
                            entry.stats_motd = mothnode.item(0).getTextContent();
                        }
                        NodeList countrynode = statselement.getElementsByTagName("country");
                        if (countrynode.getLength() > 0) {
                            entry.stats_country = countrynode.item(0).getTextContent();
                        }
                        NodeList usercountnode = statselement.getElementsByTagName("user-count");
                        if (usercountnode.getLength() > 0) {
                            try {
                                entry.stats_usercount = Integer.parseInt(usercountnode.item(0).getTextContent());
                            }
                            catch (NumberFormatException ignored) {
                            }
                         }
                    }
                }
                servers.add(entry);
            }
        }
        
        return servers;
    }
  public static void main(String[] a) throws Exception {
    String xml = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(a[0])), "UTF-8");
    int i = 0;
    for (ServerEntry e : getXmlServerEntries(xml))
      System.out.println("TeamTalk Android reads host " + (++i) + ": name=[" + e.servername + "] addr=[" + e.ipaddr + "] tcp=" + e.tcpport + " udp=" + e.udpport
        + " enc=" + e.encrypted + " user=[" + e.username + "] pass=[" + e.password + "] nick=[" + e.nickname + "] status=[" + e.statusmsg
        + "] channel=[" + e.channel + "] chpass=[" + e.chanpasswd + "]");
  }
}
