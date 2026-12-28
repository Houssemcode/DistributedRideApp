# Step 1
I read final Project 2026.pdf (2 pages) and implemented the shared common package      
  covering its full contract.                                                            
                                                                                         
  1. PDF Requirements Summary                                                            
                                                                                         
  • Auth: Login with phone number or email + password; Passenger registration (First name,
  Family name, Phone, Email, Password + confirmation, Wilaya) -> Server 3; Driver        
  registration (same fields + Vehicle type, Estimated arrival time, Availability status, 
  Profile picture) -> Server 2.                                                          
  • Passenger flow: Dashboard (welcome message, Account button, ride history, last ride  
  status, "Enter your preference for this ride!" button) -> Server 1 returns             
  Standard/Premium options (estimated price, travel time, distance, desired passenger    
  count) -> Server 2 returns matching available drivers (minimum 4) with profile pictures
  -> Server 3 chooses Instant (pickup location) or Scheduled (pickup time + location) -> 
  confirmation "Ride successfully booked." (plus Edit / Return or Close before           
  confirming) -> post-ride feedback (Positive, Negative, Neutral).                       
  • Driver flow: Receive ride requests, accept/reject rides, ride history, send post-ride
  feedback.                                                                              
  • Storage & constraints: Java RMI; separate text-file database folder per server       
  (srv1_db/, srv2_db/, srv3_db/ in this repo—note the PDF/readme prose uses server*_db/);
  append-only client records matching the PDF's Client N: format; feedback saved in both 
  client and driver files; zero files stored on the client; proper input validation.     
  • Submission note: Deadline listed as January 8, 2026, with a report detailing the     
  implementation process.                                                                
                                                                                         
  2. Created src/common/ Package                                                         
                                                                                         
  All DTOs implement Serializable (serialVersionUID = 1L), enums are implicitly          
  Serializable, and every remote interface extends java.rmi.Remote with all methods      
  throwing RemoteException.                                                              
                                                                                         
  • Enums (with display labels matching the PDF and fromString() parsing):               
      • src/common/UserRole.java (PASSENGER, DRIVER)                                     
      • src/common/RideType.java (STANDARD, PREMIUM)                                     
      • src/common/RideMode.java (INSTANT, SCHEDULED)                                    
      • src/common/RideStatus.java (PENDING, ACCEPTED, REJECTED, COMPLETED, CANCELLED)   
      • src/common/FeedbackType.java (POSITIVE, NEGATIVE, NEUTRAL)                       
  • DTO Models:                                                                          
      • src/common/Passenger.java — account fields, feedbackHistory, getFullName(),      
      withoutPassword().                                                                 
      • src/common/Driver.java — account/vehicle fields, rideType, maxPassengers,        
      estimatedArrivalMinutes, available, profilePictureName, byte[] profilePicture      
      (defensively cloned; no Swing dependency so headless servers stay clean and the    
      client builds new ImageIcon(driver.getProfilePicture()) in memory), rideHistory,   
      feedbackHistory, withoutPassword().                                                
      • src/common/RideOption.java — rideType, estimatedPrice, estimatedTravelTimeMinutes,
      distanceKm, passengerCount, maxPassengers, description.                            
      • src/common/RideRequest.java — full booking/history record matching the PDF's     
      Client N: fields plus passengerFeedback and driverFeedback.                        
      • src/common/UserSession.java — session metadata, role, and password-stripped      
      passenger/driver via forPassenger(...) and forDriver(...).                         
  • Remote Interfaces (with SERVICE_NAME and DEFAULT_PORT constants):                    
      • src/common/RideOptionService.java (RideOptionService, port 1099) —               
      getRideOptions(), getRideOptions(int), getRideOptionByType(...).                   
      • src/common/DriverService.java (DriverService, port 1100) — registerDriver,       
      authenticateDriver, getAvailableDrivers, getDriverById, updateDriverAvailability,  
      recordRideForDriver, addDriverFeedback, getDriverRideHistory.                      
      • src/common/RideManagementService.java (RideManagementService, port 1101) — login,
      registerPassenger, getPassengerById, determineRideMode, bookRide,                  
      getPassengerRideHistory, getLastRide, getDriverRideRequests, getDriverRideHistory, 
      updateRideStatus, submitPassengerFeedback, submitDriverFeedback.                   
                                                                                         
                                                                                         
  Verification                                                                           
                                                                                         
  • Compiled src/common/*.java with javac -Xlint:all — 0 errors, 0 warnings (after typing
  Passenger.feedbackHistory, Driver.rideHistory, and Driver.feedbackHistory as           
  ArrayList<String> fields to clear [serial] lint warnings; getters/setters still expose 
  List<String>). Temporary compiled output was cleaned up.                               
                                                                                         
  Ready for the next step—would you like to build Servers 1, 2, and 3 (flat-file managers
  + seed data/sample driver images) next? Also let me know if you prefer Java Swing for  
  the client later.                                            
# Step 2
All three RMI servers and their thread-safe, append-only flat-file databases are       
  implemented and verified.                                                              
                                                                                         
  │ Folder note: I used the existing workspace folders (srv1_db/, srv2_db/, srv3_db/) to 
  │ match the repo layout instead of creating duplicate server*_db/ directories.         
                                                                                         
  Server 1 — Ride Options (srv1, port 1099)                                              
                                                                                         
  • src/srv1/RideOptionFileManager.java — synchronized reader/appender (new              
  FileWriter(optionsFile, true)) for srv1_db/ride_options.txt, seeded with STANDARD (350.
  0 base, +40.0/extra passenger, max 6) and PREMIUM (650.0 base, +75.0/extra passenger,  
  max 6).                                                                                
  • src/srv1/RideOptionServiceImpl.java & src/srv1/RideOptionServer.java.                
                                                                                         
  Server 2 — Driver Info (srv2, port 1100)                                               
                                                                                         
  • src/srv2/DriverFileManager.java — synchronized, append-only event log (DRIVER|,      
  AVAILABILITY|, RIDE|, FEEDBACK|) using new FileWriter(driversFile, true), SHA-256      
  password hashing (constant-time comparison), safe avatar filename resolution/size cap  
  (5 MB), and in-memory byte[] image loading from srv2_db/images/.                       
  • src/srv2/DriverServiceImpl.java & src/srv2/DriverServer.java — returns at least 4    
  drivers per query (prioritizing matching ride tier, capacity, immediate availability,  
  and lowest ETA), always stripped of passwords.                                         
  • Pre-seeded data: srv2_db/drivers.txt with 8 sample drivers (D-001–D-008: 4 Standard +
  4 Premium; 6 Available + 2 Scheduled Only, including 6-seat options in both tiers) and 
  8 generated 128×128 avatar PNGs (driver_1.png–driver_8.png) in srv2_db/images/.        
      • Demo driver password: driver123 (stored as SHA-256 hash; e.g., 0550111222 or     
      karim.mansouri@example.com).                                                       
                                                                                         
                                                                                         
  Server 3 — Ride Management (srv3, port 1101)                                           
                                                                                         
  • src/srv3/RideFileManager.java — synchronized, append-only storage (new               
  FileWriter(file, true)) across three files created automatically inside srv3_db/:      
      • clients_auth.txt — pipe-separated PASSENGER| and FEEDBACK| records (SHA-256      
      hashed passwords).                                                                 
      • rides.txt — pipe-separated RIDE|, STATUS|, P_FEEDBACK|, and D_FEEDBACK| event log.
      • clients_rides.txt — strictly appended Client N: blocks matching the spec format  
      (written on booking with Feedback: Pending and again on feedback submission with   
      Positive/Negative/Neutral).                                                        
  • src/srv3/RideManagementServiceImpl.java & src/srv3/RideManagementServer.java — lazy  
  RMI lookup to Server 2 (servers can start in any order), unified passenger/driver login,
  canonical ride booking, legal status transition enforcement, and dual-file feedback    
  sync (Server 3 saves to rides.txt, clients_auth.txt, and clients_rides.txt, then calls 
  DriverService.addDriverFeedback(...) to append to srv2_db/drivers.txt; also logs ride  
  bookings/status updates to Server 2).                                                  
                                                                                         
  Verification                                                                           
                                                                                         
  • Compiled common, srv1, srv2, and srv3 with javac -Xlint:all — 0 errors, 0 warnings   
  (marked fileManager fields transient on the three UnicastRemoteObject implementations  
  to clear [serial] lint warnings).                                                      
  • Ran an end-to-end RMI smoke test against temporary copies of the DB folders (so your 
  repo DB files stayed clean), verifying:                                                
      • Server 1 option scaling (std(2)=390.0, prem(6)=1025.0).                          
      • Server 2 returning 4 matching drivers per tier with profilePicture bytes loaded  
      (5143 bytes) and passwords stripped.                                               
      • Server 3 passenger registration, passenger & driver login, invalid password      
      rejection, INSTANT vs SCHEDULED ride mode detection, full status lifecycle (PENDING
      -> ACCEPTED -> COMPLETED), and dual-file feedback sync (Passenger|Positive and     
      Driver|Neutral present in both clients_rides.txt and drivers.txt).                 
      • 5 concurrent bookRide calls producing 5 distinct ride IDs with zero file         
      corruption.                                                                        
      • Temporary build and test files were removed afterward.                           
                                                                                         
                                                                                         
  How to Run Locally (later)                                                             
                                                                                         
    javac -d out src/common/*.java src/srv1/*.java src/srv2/*.java src/srv3/*.java       
    java -cp out srv1.RideOptionServer                                                   
    java -cp out srv2.DriverServer                                                       
    java -cp out srv3.RideManagementServer                                               
                                                                                         
  Ready to build the stateless GUI client (src/client/) next—should I use Java Swing     
  (built into JDK 25, zero extra dependencies)?       
# Step 3
All three RMI servers are compiled into out/ and running live on separate              
  registries/ports, verified with live cross-server RMI calls.                           
                                                                                         
  Build & Bootstrap Pattern                                                              
                                                                                         
  Compiled common, srv1, srv2, and srv3 into out/ with javac -Xlint:all (0 errors, 0     
  warnings). Each server follows the same LocateRegistry.createRegistry(port) +          
  registry.rebind(...) bootstrap pattern:                                                
                                                                                         
   Server   │ Main Class          │ Port │ Binding               │ DB Folder
  ──────────┼─────────────────────┼──────┼───────────────────────┼───────────────────────
   Server 1 │ src/srv1/RideOption │ 1099 │ RideOptionService     │ srv1_db/
            │ Server.java         │      │                       │
   Server 2 │ src/srv2/DriverServ │ 1100 │ DriverService         │ srv2_db/ (with
            │ er.java             │      │                       │ images/)
   Server 3 │ src/srv3/RideManage │ 1101 │ RideManagementService │ srv3_db/ (initialized
            │ mentServer.java     │      │                       │ clients_auth.txt,
            │                     │      │                       │ rides.txt,
            │                     │      │                       │ clients_rides.txt)
                                                                                         
  Live Verification                                                                      
                                                                                         
  Verified read-only against the running daemons (no mock data written to your DB files):
                                                                                         
  • Registry 1099: [RideOptionService] — returned 2 ride options.                        
  • Registry 1100: [DriverService] — returned 4 drivers with avatar bytes (5143 bytes on 
  the first driver).                                                                     
  • Registry 1101: [RideManagementService] — called Server 2 over live RMI and returned  
  determineRideMode("D-001") = Instant.                                                  
                                                                                         
  (The first launch attempt inside the isolated sandbox prevented cross-process          
  connections, so the daemons were restarted on the host loopback and verified cleanly.) 
                                                                                         
  Splitting Across 3 Machines (Peer Validation)                                          
                                                                                         
  Pass -Djava.rmi.server.hostname=<that-machine-ip> on each server and point Server 3 at 
  Server 2's IP:                                                                         
                                                                                         
    # Machine 1 (Server 1)                                                               
    java -Djava.rmi.server.hostname=<SRV1_IP> -cp out srv1.RideOptionServer 1099 srv1_db 
                                                                                         
    # Machine 2 (Server 2)                                                               
    java -Djava.rmi.server.hostname=<SRV2_IP> -cp out srv2.DriverServer 1100 srv2_db     
                                                                                         
    # Machine 3 (Server 3 -> points to Server 2)                                         
    java -Djava.rmi.server.hostname=<SRV3_IP> -cp out srv3.RideManagementServer 1101     
    <SRV2_IP> 1100 srv3_db                                                               
                                                                                         
  (Ensure TCP ports 1099, 1100, 1101—plus ephemeral RMI object ports if firewalled—are   
  allowed between machines.)                                                             
                                                                                         
  Ready to build the stateless client (src/client/) next whenever you want—just confirm  
  Java Swing (built-in) or JavaFX.    

# Step 4

The single-window Java Swing client and input validation layer are implemented,        
  compiled into out/, and verified—while all three RMI servers remain running live on    
  ports 1099, 1100, and 1101.                                                            
                                                                                         
  Implemented Client Classes (src/client/)                                               
                                                                                         
  • src/client/RideAppClient.java — Single JFrame using CardLayout (AUTH, PASSENGER,     
  DRIVER), Nimbus look-and-feel, clean timer shutdown on exit, and optional CLI endpoint 
  flags (--srv1=host:port --srv2=host:port --srv3=host:port).                            
  • src/client/ValidationUtils.java — Pre-RMI validation for non-empty fields, email     
  (^[\w.-]+@[\w.-]+\.\w+$), Algerian phone numbers (^(05|06|07)\d{8}$), matching         
  passwords, positive integer counts, and all 58 Algerian wilayas (01 - Adrar to 58 - El 
  Meniaa).                                                                               
  • src/client/RmiClientConnector.java & src/client/UiTheme.java — Registry lookup       
  wrapper for Servers 1–3, RMI exception unwrapping, shared styling, and in-memory       
  ImageIcon creation from byte[] (with fallback initials avatar, zero local client       
  storage).                                                                              
  • src/client/AuthPanel.java — Internal CardLayout switching between:                   
      • Login: Unified Phone/Email + Password (RideManagementService.login, checking     
      Server 3 passengers first, then Server 2 drivers).                                 
      • Passenger Registration: All required fields + 58-wilaya dropdown -> Server 3.    
      • Driver Registration: All required fields + vehicle type, ride tier, max          
      passengers, ETA, availability status, and JFileChooser image picker (reads .jpg/.  
      png bytes into memory with live preview, max 5 MB) -> Server 2.                    
      • Includes an inline server host/port bar at the bottom for multi-machine peer     
      validation.                                                                        
  • src/client/PassengerPanel.java — Internal CardLayout covering:                       
      • Dashboard: Welcome header, Account button/view, Last Ride Status card, Ride      
      History table, "Enter your preference for this ride!" button, and a 2.5s auto-     
      refresh javax.swing.Timer.                                                         
      • Step A (Server 1): Standard/Premium option cards (price, travel time, distance,  
      max capacity) + desired passenger count field.                                     
      • Step B (Server 2): Scrollable list of >= 4 matching drivers with in-memory       
      ImageIcon photos, name, vehicle type, ETA, and availability status.                
      • Step C (Server 3): Automatic Instant Ride (pickup location) vs Scheduled Ride    
      (desired pickup time + location).                                                  
      • Step D (Review & Confirm): Full summary with Edit Ride Request, Return to Home   
      Page, Close, and Confirm Booking -> displays "Ride successfully booked.".          
      • Step E (Feedback): Appears automatically on the dashboard once a ride is         
      Completed, submitting Positive, Negative, or Neutral to both Server 3 and Server 2.
  • src/client/DriverPanel.java — Driver avatar/profile header with availability toggle, 
  Incoming Ride Requests table (polled every 2500 ms via javax.swing.Timer using         
  SwingWorker without overlapping polls), Accept Ride / Reject Ride, Ride History table  
  with Mark Completed, and post-ride Submit Feedback bar (Positive / Negative / Neutral).
  
  Verification
  
  • Compiled all 29 Java files across common, srv1, srv2, srv3, and client with javac -  
  Xlint:all -d out — 0 errors, 0 warnings.
  • Ran headless verification checking all 58 wilayas, regex/numeric/password validators,
  in-memory ImageIcon decoding from srv2_db/images/driver_1.png (72x72) and null fallback
  (48x48), and EDT instantiation of AuthPanel, PassengerPanel, and DriverPanel — all     
  passed.
  • Confirmed all 3 RMI server daemons (task-99, task-100, task-101) remain active on    
  ports 1099, 1100, and 1101.
  
  Launching the Client UI
  
  Run locally against the already-running servers (launch two client instances to test   
  Passenger + Driver side-by-side):
  
    java -cp out client.RideAppClient
  
  Or point to peers' machines:
  
    java -cp out client.RideAppClient --srv1=<SRV1_IP>:1099 --srv2=<SRV2_IP>:1100        
    --srv3=<SRV3_IP>:1101
  
  (Demo driver login: 0550111222 or karim.mansouri@example.com, password driver123.)   