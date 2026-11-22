use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SongItem {
    pub id: String,
    pub title: String,
    pub artist: String,
    pub duration: String,
    pub thumbnail: String,
}

pub struct InnerTubeClient {
    client: reqwest::Client,
}

impl InnerTubeClient {
    pub fn new() -> Self {
        let client = reqwest::Client::builder()
            .user_agent("Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0")
            .build()
            .unwrap_or_else(|_| reqwest::Client::new());
        Self { client }
    }

    /// Search YouTube Music using WEB_REMIX endpoint
    pub async fn search(&self, query: &str) -> Result<Vec<SongItem>, Box<dyn std::error::Error + Send + Sync>> {
        let url = "https://music.youtube.com/youtubei/v1/search?prettyPrint=false";
        let body = serde_json::json!({
            "context": {
                "client": {
                    "clientName": "WEB_REMIX",
                    "clientVersion": "1.20260707.12.00",
                    "hl": "en",
                    "gl": "US"
                }
            },
            "query": query,
            "params": "EgWKAQIIAWoKEAkQBRAKEAMQBA==" // Songs filter
        });

        let resp = self.client.post(url)
            .header("Content-Type", "application/json")
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("X-YouTube-Client-Name", "67")
            .header("X-YouTube-Client-Version", "1.20260707.12.00")
            .json(&body)
            .send()
            .await?;

        let json: serde_json::Value = resp.json().await?;
        let mut songs = Vec::new();

        // Parse search results from InnerTube response
        if let Some(contents) = json.pointer("/contents/tabbedSearchResultsRenderer/tabs/0/tabRenderer/content/sectionListRenderer/contents") {
            if let Some(sections) = contents.as_array() {
                for section in sections {
                    if let Some(items) = section.pointer("/musicShelfRenderer/contents") {
                        if let Some(items_arr) = items.as_array() {
                            for item in items_arr {
                                if let Some(renderer) = item.get("musicResponsiveListItemRenderer") {
                                    if let Some(song) = Self::parse_song_renderer(renderer) {
                                        songs.push(song);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Ok(songs)
    }

    fn parse_song_renderer(r: &serde_json::Value) -> Option<SongItem> {
        let video_id = r.pointer("/playlistItemData/videoId")
            .or_else(|| r.pointer("/flexColumns/0/musicResponsiveListItemFlexColumnRenderer/text/runs/0/navigationEndpoint/watchEndpoint/videoId"))?
            .as_str()?
            .to_string();

        let title = r.pointer("/flexColumns/0/musicResponsiveListItemFlexColumnRenderer/text/runs/0/text")?
            .as_str()?
            .to_string();

        let artist = r.pointer("/flexColumns/1/musicResponsiveListItemFlexColumnRenderer/text/runs/0/text")
            .and_then(|v| v.as_str())
            .unwrap_or("Artis")
            .to_string();

        let duration = r.pointer("/fixedColumns/0/musicResponsiveListItemFixedColumnRenderer/text/runs/0/text")
            .and_then(|v| v.as_str())
            .unwrap_or("0:00")
            .to_string();

        let thumbnail = r.pointer("/thumbnail/musicThumbnailRenderer/thumbnail/thumbnails/0/url")
            .and_then(|v| v.as_str())
            .unwrap_or("")
            .to_string();

        Some(SongItem {
            id: video_id,
            title,
            artist,
            duration,
            thumbnail,
        })
    }

    /// Resolve stream audio URL using IOS client (no cipher / n-sig required)
    pub async fn resolve_stream_url(&self, video_id: &str) -> Result<String, Box<dyn std::error::Error + Send + Sync>> {
        let url = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false";
        let body = serde_json::json!({
            "context": {
                "client": {
                    "clientName": "IOS",
                    "clientVersion": "19.29.1",
                    "deviceModel": "iPhone16,2",
                    "hl": "en",
                    "gl": "US"
                }
            },
            "videoId": video_id
        });

        let resp = self.client.post(url)
            .header("Content-Type", "application/json")
            .header("User-Agent", "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X; en_US)")
            .header("X-YouTube-Client-Name", "5")
            .header("X-YouTube-Client-Version", "19.29.1")
            .json(&body)
            .send()
            .await?;

        let json: serde_json::Value = resp.json().await?;

        // 1. Look in adaptiveFormats for audio stream
        if let Some(formats) = json.pointer("/streamingData/adaptiveFormats").and_then(|f| f.as_array()) {
            for f in formats {
                let mime = f.get("mimeType").and_then(|m| m.as_str()).unwrap_or("");
                if mime.starts_with("audio/") {
                    if let Some(stream_url) = f.get("url").and_then(|u| u.as_str()) {
                        return Ok(stream_url.to_string());
                    }
                }
            }
        }

        // 2. Fallback to standard formats
        if let Some(formats) = json.pointer("/streamingData/formats").and_then(|f| f.as_array()) {
            for f in formats {
                if let Some(stream_url) = f.get("url").and_then(|u| u.as_str()) {
                    return Ok(stream_url.to_string());
                }
            }
        }

        // 3. Fallback to public Invidious / Piped audio proxy
        let piped_url = format!("https://pipedapi.kavin.rocks/streams/{}", video_id);
        if let Ok(piped_resp) = self.client.get(&piped_url).send().await {
            if let Ok(piped_json) = piped_resp.json::<serde_json::Value>().await {
                if let Some(audio_streams) = piped_json.get("audioStreams").and_then(|a| a.as_array()) {
                    if let Some(first) = audio_streams.first() {
                        if let Some(u) = first.get("url").and_then(|u| u.as_str()) {
                            return Ok(u.to_string());
                        }
                    }
                }
            }
        }

        Err(format!("Tidak dapat menemukan URL stream untuk videoId: {}", video_id).into())
    }
}
