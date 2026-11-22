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

    #[allow(dead_code)]
    /// Resolve stream audio URL using yt-dlp binary (fast, rock solid, native AAC/m4a)
    pub async fn resolve_stream_url(&self, video_id: &str) -> Result<String, Box<dyn std::error::Error + Send + Sync>> {
        let current_exe = std::env::current_exe().unwrap_or_default();
        let current_dir = current_exe.parent().unwrap_or(std::path::Path::new(""));

        // Search candidate paths for yt-dlp
        let candidate_paths = vec![
            std::path::PathBuf::from("desktop/bin/yt-dlp.exe"),
            std::path::PathBuf::from("bin/yt-dlp.exe"),
            std::path::PathBuf::from("yt-dlp.exe"),
            current_dir.join("yt-dlp.exe"),
            current_dir.join("bin/yt-dlp.exe"),
            std::path::PathBuf::from(r"C:\Users\heri\serenade\desktop\bin\yt-dlp.exe"),
        ];

        let mut bin_path = None;
        for p in candidate_paths {
            if p.exists() {
                bin_path = Some(p);
                break;
            }
        }

        let cmd_target = bin_path.unwrap_or_else(|| std::path::PathBuf::from("yt-dlp"));

        let output = tokio::process::Command::new(&cmd_target)
            .args(["-g", "-f", "ba[ext=m4a]/ba", "--no-warnings", &format!("https://www.youtube.com/watch?v={}", video_id)])
            .output()
            .await?;

        if output.status.success() {
            let stdout = String::from_utf8_lossy(&output.stdout);
            for line in stdout.lines() {
                let trimmed = line.trim();
                if trimmed.starts_with("http://") || trimmed.starts_with("https://") {
                    return Ok(trimmed.to_string());
                }
            }
        }

        let stderr = String::from_utf8_lossy(&output.stderr);
        Err(format!("Gagal ekstrak URL stream: {}", stderr).into())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[tokio::test]
    async fn test_ytdlp_resolver() {
        let client = InnerTubeClient::new();
        let video_id = "RtK4E61x3Fs"; // Hindia - Cincin
        let res = client.resolve_stream_url(video_id).await;
        match res {
            Ok(url) => {
                println!("RESOLVED DIRECT STREAM URL: {}", &url[..80]);
                assert!(url.starts_with("https://"));
            }
            Err(e) => panic!("Resolution failed: {}", e),
        }
    }
}
